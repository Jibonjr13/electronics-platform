package com.electronics.backend.controller;
import com.electronics.backend.service.MarketplaceCommerceService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController @RequestMapping("/api/marketplace")
public class MarketplaceCommerceController {
 private final MarketplaceCommerceService service;
 public MarketplaceCommerceController(MarketplaceCommerceService service){this.service=service;}
 @PostMapping("/orders") @PreAuthorize("hasRole('CUSTOMER')") public Map<String,Object> place(@AuthenticationPrincipal Jwt jwt,@RequestBody(required=false) Map<String,Object> body){if(body==null||body.get("listingId")==null)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"listingId is required");try{return service.placeOrder(jwt.getSubject(),Long.parseLong(body.get("listingId").toString()),(String)body.get("note"));}catch(NumberFormatException ex){throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Invalid listingId");}}
 @GetMapping("/orders/purchases") @PreAuthorize("hasRole('CUSTOMER')") public List<Map<String,Object>> purchases(@AuthenticationPrincipal Jwt jwt){return service.purchases(jwt.getSubject());}
 @GetMapping("/orders/selling") @PreAuthorize("hasRole('CUSTOMER')") public List<Map<String,Object>> selling(@AuthenticationPrincipal Jwt jwt){return service.sellerOrders(jwt.getSubject());}
 @PatchMapping("/orders/{id}") @PreAuthorize("hasRole('CUSTOMER')") public Map<String,Object> update(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,@RequestBody Map<String,String> body){return service.updateOrder(jwt.getSubject(),id,body.get("status"),body.get("note"));}
 @PostMapping("/listings/{id}/reviews") @PreAuthorize("hasRole('CUSTOMER')") public void review(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,@RequestBody(required=false) Map<String,Object> body){if(body==null||body.get("rating")==null)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"rating is required");try{service.review(jwt.getSubject(),id,Integer.parseInt(body.get("rating").toString()),(String)body.get("comment"));}catch(NumberFormatException ex){throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Invalid rating");}}
 @PostMapping("/reports") @PreAuthorize("hasRole('CUSTOMER')") public void report(@AuthenticationPrincipal Jwt jwt,@RequestBody(required=false) Map<String,Object> body){if(body==null||body.get("reason")==null)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"reason is required");Object listing=body.get("listingId"),user=body.get("reportedUserId");try{service.report(jwt.getSubject(),listing==null?null:Long.valueOf(listing.toString()),user==null?null:Long.valueOf(user.toString()),String.valueOf(body.get("reason")),(String)body.get("details"));}catch(NumberFormatException ex){throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Invalid report target");}}
 @GetMapping("/admin/reports") @PreAuthorize("hasRole('ADMIN')") public List<Map<String,Object>> reports(){return service.adminReports();}
 @GetMapping("/admin/moderation-history") @PreAuthorize("hasRole('ADMIN')") public List<Map<String,Object>> history(){return service.moderationHistory();}
 @PostMapping("/admin/reports/{id}/moderate") @PreAuthorize("hasRole('ADMIN')") public void moderate(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,@RequestBody(required=false) Map<String,String> body){if(body==null||body.get("action")==null)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"action is required");service.moderate(jwt.getSubject(),id,body.get("action"),body.get("notes"));}
}
