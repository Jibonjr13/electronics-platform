package com.electronics.backend.service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
@Service
public class MarketplaceActivityService {
 private final JdbcTemplate jdbc;
 public MarketplaceActivityService(JdbcTemplate jdbc){this.jdbc=jdbc;}
 @Transactional public void record(String email,Long listingId,String type,String searchTerm){
  var users=jdbc.queryForList("SELECT id,marketplace_restricted FROM users WHERE email=? AND account_status='ACTIVE'",email);
  if(users.isEmpty()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
  if(Boolean.TRUE.equals(users.get(0).get("marketplace_restricted"))) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Marketplace access is restricted.");
  Long uid=((Number)users.get(0).get("id")).longValue();
  String activity=type==null?"":type.toUpperCase(Locale.ROOT);
  if(!List.of("VIEW","SAVE","SEARCH","MESSAGE","INQUIRY","CATEGORY").contains(activity)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Invalid activity type");
  Long categoryId=null;
  if(listingId!=null){List<Long> ids=jdbc.query("SELECT category_id FROM marketplace_listings WHERE id=?",(rs,n)->rs.getLong(1),listingId);if(ids.isEmpty())throw new ResponseStatusException(HttpStatus.NOT_FOUND);categoryId=ids.get(0);}
  String term=searchTerm==null?null:searchTerm.trim();if(term!=null&&term.length()>160)term=term.substring(0,160);
  jdbc.update("INSERT INTO marketplace_user_activity(user_id,listing_id,activity_type,category_id,search_term) VALUES(?,?,?,?,?)",uid,listingId,activity,categoryId,term);
 }
}
