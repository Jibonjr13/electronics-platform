package com.electronics.backend.scheduler;
import com.electronics.backend.service.AppNotificationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
@Component public class MarketplaceExpiryScheduler {
 private final JdbcTemplate jdbc; private final AppNotificationService notifications;
 public MarketplaceExpiryScheduler(JdbcTemplate jdbc,AppNotificationService notifications){this.jdbc=jdbc;this.notifications=notifications;}
 @Scheduled(cron="0 20 2 * * *") public void expireListings(){
  var expired=jdbc.queryForList("SELECT id,seller_user_id FROM marketplace_listings WHERE status='ACTIVE' AND expires_at IS NOT NULL AND expires_at < NOW(6)");
  for(var row:expired){long listing=((Number)row.get("id")).longValue(),seller=((Number)row.get("seller_user_id")).longValue();int changed=jdbc.update("UPDATE marketplace_listings SET status='EXPIRED' WHERE id=? AND status='ACTIVE'",listing);if(changed>0)notifications.createInAppOnly(seller,null,"MARKETPLACE_LISTING_STATUS","Your listing expired","Your Marketplace listing has expired. You can renew it from Selling.","/marketplace?tab=selling", "marketplace-expired:"+listing);}
 }
}
