package com.electronics.backend.controller;

import com.electronics.backend.service.MarketplaceMessagingService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/marketplace")
@PreAuthorize("hasRole('CUSTOMER')")
public class MarketplaceMessagingController {
 private final MarketplaceMessagingService service;
 public MarketplaceMessagingController(MarketplaceMessagingService service){this.service=service;}
 @PostMapping("/conversations") public Map<String,Object> start(@AuthenticationPrincipal Jwt jwt,@RequestBody(required=false) Map<String,Object> body){if(body==null||body.get("listingId")==null)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"listingId is required");try{return service.start(jwt.getSubject(),Long.parseLong(body.get("listingId").toString()));}catch(NumberFormatException ex){throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Invalid listingId");}}
 @GetMapping("/conversations") public List<Map<String,Object>> list(@AuthenticationPrincipal Jwt jwt){return service.list(jwt.getSubject());}
 @GetMapping("/conversations/{id}") public Map<String,Object> messages(@AuthenticationPrincipal Jwt jwt,@PathVariable long id){return service.messages(jwt.getSubject(),id);}
 @PostMapping("/conversations/{id}/messages") public Map<String,Object> send(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,@RequestBody(required=false) Map<String,String> body){if(body==null)throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Message payload is required");return service.send(jwt.getSubject(),id,body.get("body"),body.get("type"),body.get("attachmentUrl"));}

 @PutMapping("/conversations/{id}/messages/{messageId}") public Map<String,Object> edit(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,@PathVariable long messageId,@RequestBody(required=false) Map<String,String> body){return service.editMessage(jwt.getSubject(),id,messageId,body==null?null:body.get("body"));}
 @DeleteMapping("/conversations/{id}/messages/{messageId}") public void deleteMessage(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,@PathVariable long messageId,@RequestParam(defaultValue="false") boolean everyone){service.deleteMessage(jwt.getSubject(),id,messageId,everyone);}
 @DeleteMapping("/conversations/{id}") public void deleteConversation(@AuthenticationPrincipal Jwt jwt,@PathVariable long id){service.deleteConversation(jwt.getSubject(),id);}
 @GetMapping("/conversations/{id}/media") public List<Map<String,Object>> media(@AuthenticationPrincipal Jwt jwt,@PathVariable long id){return service.media(jwt.getSubject(),id);}
 @GetMapping("/message-permission") public Map<String,Object> messagePermission(@AuthenticationPrincipal Jwt jwt){return service.messagePermission(jwt.getSubject());}
 @PutMapping("/message-permission") public void setMessagePermission(@AuthenticationPrincipal Jwt jwt,@RequestBody Map<String,Boolean> body){service.setMessagePermission(jwt.getSubject(),body!=null&&Boolean.TRUE.equals(body.get("allowMessages")));}
 @PatchMapping("/conversations/{id}/mute") public void mute(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,@RequestBody Map<String,Boolean> body){service.setMuted(jwt.getSubject(),id,body!=null&&Boolean.TRUE.equals(body.get("muted")));}
 @PostMapping("/presence/heartbeat") public void heartbeat(@AuthenticationPrincipal Jwt jwt){service.heartbeat(jwt.getSubject());}
 @PostMapping("/conversations/{id}/typing") public void typing(@AuthenticationPrincipal Jwt jwt,@PathVariable long id,@RequestBody(required=false) Map<String,Boolean> body){service.typing(jwt.getSubject(),id,body!=null&&Boolean.TRUE.equals(body.get("active")));}
 @GetMapping("/conversations/{id}/presence") public Map<String,Object> presence(@AuthenticationPrincipal Jwt jwt,@PathVariable long id){return service.presence(jwt.getSubject(),id);}
 @GetMapping("/blocks") public List<Map<String,Object>> blockedUsers(@AuthenticationPrincipal Jwt jwt){return service.blockedUsers(jwt.getSubject());}
 @PostMapping("/blocks/{userId}") public void block(@AuthenticationPrincipal Jwt jwt,@PathVariable long userId){service.block(jwt.getSubject(),userId);}
 @DeleteMapping("/blocks/{userId}") public void unblock(@AuthenticationPrincipal Jwt jwt,@PathVariable long userId){service.unblock(jwt.getSubject(),userId);}
}
