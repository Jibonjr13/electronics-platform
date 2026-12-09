package com.electronics.backend.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@Service
public class MarketplaceMessagingService {
    private final JdbcTemplate jdbc;
    private final SimpMessagingTemplate realtime;
    private final AppNotificationService notifications;
    private final MarketplaceMessageGuard guard;
    private final MarketplaceChatImageService chatImages;
    public MarketplaceMessagingService(JdbcTemplate jdbc, SimpMessagingTemplate realtime, AppNotificationService notifications, MarketplaceMessageGuard guard, MarketplaceChatImageService chatImages) {
        this.guard=guard; this.chatImages=chatImages;
        this.jdbc=jdbc; this.realtime=realtime; this.notifications=notifications;
    }
    private long userId(String email) {
        List<Map<String,Object>> ids=jdbc.queryForList("SELECT id,marketplace_restricted FROM users WHERE email=? AND account_status='ACTIVE'", email);
        if(ids.isEmpty()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        if(Boolean.TRUE.equals(ids.get(0).get("marketplace_restricted"))) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Marketplace access is restricted.");
        return ((Number)ids.get(0).get("id")).longValue();
    }
    @Transactional
    public Map<String,Object> start(String email,long listingId) {
        long buyer=userId(email);

        var rows=jdbc.queryForList("SELECT l.seller_user_id FROM marketplace_listings l JOIN users u ON u.id=l.seller_user_id WHERE l.id=? AND l.status='ACTIVE' AND u.account_status='ACTIVE' AND u.marketplace_restricted=FALSE",listingId);
        if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Listing not available");
        long seller=((Number)rows.get(0).get("seller_user_id")).longValue();
        if(seller==buyer) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"You cannot message yourself");
        if(blocked(buyer,seller)) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Messaging is unavailable");
        Boolean allowed=jdbc.queryForObject("SELECT COALESCE((SELECT allow_messages FROM marketplace_message_permissions WHERE user_id=?),TRUE)",Boolean.class,seller);
        if(!Boolean.TRUE.equals(allowed)) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"This seller is not accepting new messages.");
        // One thread per pair of users: reuse it (in either direction) and just point it at the listing being discussed.
        List<Map<String,Object>> existing=jdbc.queryForList("SELECT id FROM marketplace_conversations WHERE (buyer_user_id=? AND seller_user_id=?) OR (buyer_user_id=? AND seller_user_id=?) ORDER BY id LIMIT 1",buyer,seller,seller,buyer);
        Long id;
        if(!existing.isEmpty()) {
            id=((Number)existing.get(0).get("id")).longValue();
            jdbc.update("UPDATE marketplace_conversations SET listing_id=?,buyer_deleted_at=IF(buyer_user_id=?,NULL,buyer_deleted_at),seller_deleted_at=IF(seller_user_id=?,NULL,seller_deleted_at) WHERE id=?",listingId,buyer,buyer,id);
        } else {
            jdbc.update("INSERT INTO marketplace_conversations(buyer_user_id,seller_user_id,listing_id,last_message_at) VALUES(?,?,?,NOW(6)) ON DUPLICATE KEY UPDATE id=LAST_INSERT_ID(id),listing_id=VALUES(listing_id)",buyer,seller,listingId);
            id=jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
        }
        return conversation(email,id);
    }
    private boolean blocked(long a,long b) { return jdbc.queryForObject("SELECT COUNT(*) FROM marketplace_user_blocks WHERE (blocker_user_id=? AND blocked_user_id=?) OR (blocker_user_id=? AND blocked_user_id=?)",Integer.class,a,b,b,a)>0; }
    private long authorized(String email,long conversationId) {
        long uid=userId(email);
        Integer count=jdbc.queryForObject("SELECT COUNT(*) FROM marketplace_conversations WHERE id=? AND (buyer_user_id=? OR seller_user_id=?)",Integer.class,conversationId,uid,uid);
        if(count==null||count==0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return uid;
    }
    public List<Map<String,Object>> list(String email) {
        long uid=userId(email);
        return jdbc.queryForList("SELECT c.id,c.listing_id,l.title listing_title,l.image_url,l.price, c.last_message_at, IF(c.buyer_user_id=?,c.seller_user_id,c.buyer_user_id) other_user_id, IF(c.buyer_user_id=?,s.name,b.name) other_name, IF(c.buyer_user_id=?,s.username,b.username) other_username, IF(c.buyer_user_id=?,s.avatar_url,b.avatar_url) other_avatar_url, IF(c.buyer_user_id=?,c.buyer_muted,c.seller_muted) muted, (SELECT IF(m.deleted_at IS NOT NULL,'Message unsent',m.body) FROM marketplace_messages m WHERE m.conversation_id=c.id ORDER BY m.id DESC LIMIT 1) last_message, (SELECT COUNT(*) FROM marketplace_messages m WHERE m.conversation_id=c.id AND m.sender_user_id<>? AND m.read_at IS NULL AND m.hidden_for_recipient_at IS NULL AND m.deleted_at IS NULL) unread_count FROM marketplace_conversations c JOIN marketplace_listings l ON l.id=c.listing_id JOIN users b ON b.id=c.buyer_user_id JOIN users s ON s.id=c.seller_user_id WHERE ((c.buyer_user_id=? AND c.buyer_deleted_at IS NULL) OR (c.seller_user_id=? AND c.seller_deleted_at IS NULL)) ORDER BY c.last_message_at DESC,c.id DESC",uid,uid,uid,uid,uid,uid,uid,uid);
    }
    public Map<String,Object> conversation(String email,long id) {
        long uid=authorized(email,id);
        List<Map<String,Object>> rows=jdbc.queryForList("SELECT c.id,c.listing_id,l.title listing_title,l.image_url,l.price,c.buyer_user_id,c.seller_user_id,IF(c.buyer_user_id=?,s.name,b.name) other_name,IF(c.buyer_user_id=?,s.username,b.username) other_username FROM marketplace_conversations c JOIN marketplace_listings l ON l.id=c.listing_id JOIN users b ON b.id=c.buyer_user_id JOIN users s ON s.id=c.seller_user_id WHERE c.id=?",uid,uid,id);
        return rows.get(0);
    }
    @Transactional
    public Map<String,Object> messages(String email,long id) {
        long uid=authorized(email,id);
        jdbc.update("UPDATE marketplace_messages SET read_at=NOW(6) WHERE conversation_id=? AND sender_user_id<>? AND read_at IS NULL",id,uid);
        return Map.of("conversation",conversation(email,id),"messages",jdbc.queryForList("SELECT m.id,m.sender_user_id,u.name sender_name,m.message_type,m.body,m.attachment_url,m.created_at,m.read_at,m.edited_at,m.deleted_at FROM marketplace_messages m JOIN users u ON u.id=m.sender_user_id WHERE m.conversation_id=? AND ((m.sender_user_id=? AND m.hidden_for_sender_at IS NULL) OR (m.sender_user_id<>? AND m.hidden_for_recipient_at IS NULL)) ORDER BY m.id ASC LIMIT 300",id,uid,uid));
    }
    @Transactional
    public Map<String,Object> send(String email,long id,String body,String type,String attachment) {
        long uid=authorized(email,id);

        long recipientUserId=otherUser(id,uid);
        if(blocked(uid,recipientUserId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Messaging is unavailable");
        Boolean acceptsMessages=jdbc.queryForObject("SELECT COALESCE((SELECT allow_messages FROM marketplace_message_permissions WHERE user_id=?),TRUE)",Boolean.class,recipientUserId);
        if(!Boolean.TRUE.equals(acceptsMessages)) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"This user is not accepting new messages.");
        String t=type==null?"TEXT":type.toUpperCase(Locale.ROOT);
        if(!List.of("TEXT","IMAGE").contains(t)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid message type");
        String content=guard.clean(body==null?"":body.trim());
        if(t.equals("TEXT")&&(content.isEmpty()||content.length()>5000)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Message must be 1-5000 characters");
        if(t.equals("IMAGE")&&!chatImages.ownedUpload(attachment,uid,id)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid image attachment");
        if(t.equals("TEXT")) attachment=null;
        jdbc.update("INSERT INTO marketplace_messages(conversation_id,sender_user_id,message_type,body,attachment_url) VALUES(?,?,?,?,?)",id,uid,t,content.isEmpty()?null:content,attachment);
        jdbc.update("UPDATE marketplace_conversations SET last_message_at=NOW(6),buyer_deleted_at=NULL,seller_deleted_at=NULL WHERE id=?",id);
        jdbc.update("INSERT INTO marketplace_user_activity(user_id,listing_id,activity_type,category_id) SELECT ?,l.id,'MESSAGE',l.category_id FROM marketplace_conversations c JOIN marketplace_listings l ON l.id=c.listing_id WHERE c.id=?",uid,id);
        Map<String,Object> message=jdbc.queryForMap("SELECT m.id,m.conversation_id,m.sender_user_id,u.name sender_name,m.message_type,m.body,m.attachment_url,m.created_at,m.read_at FROM marketplace_messages m JOIN users u ON u.id=m.sender_user_id WHERE m.id=LAST_INSERT_ID() OR m.id=(SELECT MAX(id) FROM marketplace_messages WHERE conversation_id=?) ORDER BY m.id DESC LIMIT 1",id);
        long recipient=otherUser(id,uid);
        String recipientEmail=jdbc.queryForObject("SELECT email FROM users WHERE id=?",String.class,recipient);
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(new org.springframework.transaction.support.TransactionSynchronization() {
                @Override public void afterCommit() { try { realtime.convertAndSendToUser(recipientEmail,"/queue/marketplace",message); } catch(RuntimeException ignored) {} }
            });
        }
        Boolean muted=jdbc.queryForObject("SELECT IF(buyer_user_id=?,seller_muted,buyer_muted) FROM marketplace_conversations WHERE id=?",Boolean.class,uid,id);
        if(!Boolean.TRUE.equals(muted)) notifications.createInAppOnly(recipient,uid,"MARKETPLACE_MESSAGE","New Marketplace message","You received a message about a listing.","/marketplace?tab=inbox&conversation="+id,"marketplace-message:"+message.get("id"));
        return message;
    }

    @Transactional
    public Map<String,Object> editMessage(String email,long conversationId,long messageId,String body) {
        long uid=authorized(email,conversationId);

        String content=guard.clean(body==null?"":body.trim());
        if(content.isEmpty()||content.length()>5000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Message must be 1-5000 characters");
        int changed=jdbc.update("UPDATE marketplace_messages SET body=?,edited_at=NOW(6) WHERE id=? AND conversation_id=? AND sender_user_id=? AND message_type='TEXT' AND deleted_at IS NULL AND created_at>=DATE_SUB(NOW(6),INTERVAL 15 MINUTE)",content,messageId,conversationId,uid);
        if(changed==0) throw new ResponseStatusException(HttpStatus.CONFLICT,"Message can no longer be edited (15-minute limit) or does not belong to you");
        return jdbc.queryForMap("SELECT id,conversation_id,sender_user_id,message_type,body,attachment_url,created_at,read_at,edited_at,deleted_at FROM marketplace_messages WHERE id=?",messageId);
    }
    @Transactional
    public void deleteMessage(String email,long conversationId,long messageId,boolean everyone) {
        long uid=authorized(email,conversationId);

        if(everyone) {
            List<Map<String,Object>> before=jdbc.queryForList("SELECT attachment_url FROM marketplace_messages WHERE id=? AND conversation_id=? AND sender_user_id=?",messageId,conversationId,uid);
            int changed=jdbc.update("UPDATE marketplace_messages SET deleted_at=NOW(6),body=NULL,attachment_url=NULL WHERE id=? AND conversation_id=? AND sender_user_id=? AND deleted_at IS NULL",messageId,conversationId,uid);
            if(changed==0) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Message not found or not yours");
            if(!before.isEmpty()&&before.get(0).get("attachment_url") instanceof String url) chatImages.delete(url);
        } else {
            int changed=jdbc.update("UPDATE marketplace_messages SET hidden_for_sender_at=IF(sender_user_id=?,NOW(6),hidden_for_sender_at),hidden_for_recipient_at=IF(sender_user_id<>?,NOW(6),hidden_for_recipient_at) WHERE id=? AND conversation_id=? AND deleted_at IS NULL",uid,uid,messageId,conversationId);
            if(changed==0) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Message not found");
        }
    }
    @Transactional
    public void deleteConversation(String email,long conversationId) {
        long uid=authorized(email,conversationId);
        jdbc.update("UPDATE marketplace_conversations SET buyer_deleted_at=IF(buyer_user_id=?,NOW(6),buyer_deleted_at),seller_deleted_at=IF(seller_user_id=?,NOW(6),seller_deleted_at) WHERE id=?",uid,uid,conversationId);
    }
    public List<Map<String,Object>> media(String email,long conversationId) {
        long uid=authorized(email,conversationId);
        return jdbc.queryForList("SELECT id,attachment_url,created_at FROM marketplace_messages WHERE conversation_id=? AND message_type='IMAGE' AND attachment_url IS NOT NULL AND deleted_at IS NULL AND ((sender_user_id=? AND hidden_for_sender_at IS NULL) OR (sender_user_id<>? AND hidden_for_recipient_at IS NULL)) ORDER BY id DESC",conversationId,uid,uid);
    }
    @Transactional public void setMessagePermission(String email,boolean allowed) {
        long uid=userId(email);
        jdbc.update("INSERT INTO marketplace_message_permissions(user_id,allow_messages) VALUES(?,?) ON DUPLICATE KEY UPDATE allow_messages=VALUES(allow_messages)",uid,allowed);
    }
    public Map<String,Object> messagePermission(String email) {
        long uid=userId(email);
        return jdbc.queryForMap("SELECT COALESCE((SELECT allow_messages FROM marketplace_message_permissions WHERE user_id=?),TRUE) allow_messages",uid);
    }

    @Transactional public void setMuted(String email,long conversationId,boolean muted) {
        long uid=authorized(email,conversationId);
        jdbc.update("UPDATE marketplace_conversations SET buyer_muted=IF(buyer_user_id=?, ?,buyer_muted),seller_muted=IF(seller_user_id=?, ?,seller_muted) WHERE id=?",uid,muted,uid,muted,conversationId);
    }
    @Transactional public void heartbeat(String email) { long uid=userId(email); jdbc.update("INSERT INTO marketplace_user_presence(user_id,last_active_at) VALUES(?,NOW(6)) ON DUPLICATE KEY UPDATE last_active_at=NOW(6)",uid); }
    @Transactional public void typing(String email,long conversationId,boolean active) { long uid=authorized(email,conversationId); if(active) jdbc.update("INSERT INTO marketplace_conversation_typing(conversation_id,user_id,updated_at) VALUES(?,?,NOW(6)) ON DUPLICATE KEY UPDATE updated_at=NOW(6)",conversationId,uid); else jdbc.update("DELETE FROM marketplace_conversation_typing WHERE conversation_id=? AND user_id=?",conversationId,uid); }
    public Map<String,Object> presence(String email,long conversationId) { long uid=authorized(email,conversationId); long other=otherUser(conversationId,uid); return jdbc.queryForMap("SELECT IF(COALESCE(TIMESTAMPDIFF(SECOND,p.last_active_at,NOW(6)),999999)<90,TRUE,FALSE) online,p.last_active_at last_active_at,EXISTS(SELECT 1 FROM marketplace_conversation_typing t WHERE t.conversation_id=? AND t.user_id=? AND t.updated_at>DATE_SUB(NOW(6),INTERVAL 8 SECOND)) typing FROM users u LEFT JOIN marketplace_user_presence p ON p.user_id=u.id WHERE u.id=?",conversationId,other,other); }

    private long otherUser(long id,long uid) { return jdbc.queryForObject("SELECT IF(buyer_user_id=?,seller_user_id,buyer_user_id) FROM marketplace_conversations WHERE id=?",Long.class,uid,id); }
    public List<Map<String,Object>> blockedUsers(String email) {
        long uid = userId(email);
        return jdbc.queryForList(
            "SELECT u.id, u.name, u.username, u.avatar_url FROM marketplace_user_blocks b JOIN users u ON u.id=b.blocked_user_id WHERE b.blocker_user_id=? AND u.account_status='ACTIVE' ORDER BY u.name ASC",
            uid
        );
    }
    @Transactional public void block(String email,long target) { long uid=userId(email); if(uid==target) throw new ResponseStatusException(HttpStatus.BAD_REQUEST); if(jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE id=?",Integer.class,target)==0) throw new ResponseStatusException(HttpStatus.NOT_FOUND); jdbc.update("INSERT IGNORE INTO marketplace_user_blocks(blocker_user_id,blocked_user_id) VALUES(?,?)",uid,target); }
    @Transactional public void unblock(String email,long target) { jdbc.update("DELETE FROM marketplace_user_blocks WHERE blocker_user_id=? AND blocked_user_id=?",userId(email),target); }
}
