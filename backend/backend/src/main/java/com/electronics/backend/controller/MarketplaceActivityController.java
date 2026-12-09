package com.electronics.backend.controller;
import com.electronics.backend.service.MarketplaceActivityService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController @RequestMapping("/api/marketplace/activity") @PreAuthorize("hasRole('CUSTOMER')")
public class MarketplaceActivityController {
 private final MarketplaceActivityService service;
 public MarketplaceActivityController(MarketplaceActivityService service){this.service=service;}
 @PostMapping public void record(@AuthenticationPrincipal Jwt jwt,@RequestBody(required=false) Map<String,Object> body){if(body==null||body.get("type")==null)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"type is required");Object id=body.get("listingId");try{service.record(jwt.getSubject(),id==null?null:Long.valueOf(id.toString()),String.valueOf(body.get("type")),(String)body.get("searchTerm"));}catch(NumberFormatException ex){throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Invalid listingId");}}
}
