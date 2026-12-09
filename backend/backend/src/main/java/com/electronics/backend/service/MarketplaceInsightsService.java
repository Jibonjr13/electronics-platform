package com.electronics.backend.service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;
@Service public class MarketplaceInsightsService {
 private final JdbcTemplate jdbc;
 public MarketplaceInsightsService(JdbcTemplate jdbc){this.jdbc=jdbc;}
 public Map<String,Object> sellerProfile(String username){
  var rows=jdbc.queryForList("SELECT u.id,u.name display_name,u.username,u.avatar_url profile_photo,u.created_at member_since,(SELECT CONCAT(pl.city,', ',pl.district) FROM marketplace_listings pl WHERE pl.seller_user_id=u.id ORDER BY pl.created_at DESC LIMIT 1) general_location,AVG(r.rating) seller_rating,COUNT(DISTINCT r.id) review_count,(SELECT COUNT(*) FROM marketplace_listings l WHERE l.seller_user_id=u.id AND l.status='ACTIVE') active_listings,(SELECT COUNT(*) FROM marketplace_orders o WHERE o.seller_user_id=u.id AND o.status='COMPLETED') completed_sales FROM users u LEFT JOIN marketplace_reviews r ON r.seller_user_id=u.id WHERE u.username=? AND u.account_status='ACTIVE' GROUP BY u.id,u.name,u.username,u.avatar_url,u.created_at",username);
  if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  Map<String,Object> profile=new java.util.HashMap<>(rows.get(0));Long id=((Number)profile.get("id")).longValue();profile.remove("id");profile.put("reviews",jdbc.queryForList("SELECT r.rating,r.comment,r.created_at,u.name reviewer_name FROM marketplace_reviews r JOIN users u ON u.id=r.reviewer_user_id WHERE r.seller_user_id=? ORDER BY r.created_at DESC LIMIT 20",id));profile.put("listings",jdbc.queryForList("SELECT id,title,price,image_url,city,district FROM marketplace_listings WHERE seller_user_id=? AND status='ACTIVE' ORDER BY created_at DESC LIMIT 24",id));return profile;
 }
 public Map<String,Object> insights(String email,long listingId){
  Long owner=jdbc.query("SELECT u.id FROM users u WHERE u.email=? AND u.account_status='ACTIVE' AND u.marketplace_restricted=FALSE",rs->rs.next()?rs.getLong(1):null,email);
  if(owner==null)throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
  var rows=jdbc.queryForList("SELECT l.view_count views,(SELECT COUNT(*) FROM marketplace_saved_listings s WHERE s.listing_id=l.id) saves,(SELECT COUNT(*) FROM marketplace_messages m JOIN marketplace_conversations c ON c.id=m.conversation_id WHERE c.listing_id=l.id) messages,l.status FROM marketplace_listings l WHERE l.id=? AND l.seller_user_id=?",listingId,owner);
  if(rows.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  return rows.get(0);
 }
}
