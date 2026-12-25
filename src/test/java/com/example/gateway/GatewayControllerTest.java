package com.example.gateway;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class GatewayControllerTest {
    @Test void windowBoundaries(){assertEquals(0,GatewayController.windowStart(59));assertEquals(60,GatewayController.windowStart(60));assertEquals(60,GatewayController.windowStart(119));assertEquals(120,GatewayController.windowStart(120));}
    @Test void hashIsDeterministicAndNotRawKey(){assertEquals(GatewayController.hash("key"),GatewayController.hash("key"));assertNotEquals("key",GatewayController.hash("key"));assertEquals(64,GatewayController.hash("key").length());}
    @Test void missingAndRevokedKeysRejected(){MongoTemplate mongo=mock(MongoTemplate.class);GatewayController gateway=new GatewayController(mongo,"administrator");assertEquals(401,assertThrows(ResponseStatusException.class,()->gateway.client(null)).getStatusCode().value());when(mongo.findById(anyString(),eq(Document.class),eq(GatewayController.KEYS))).thenReturn(new Document("_id","id").append("active",false));assertEquals(401,assertThrows(ResponseStatusException.class,()->gateway.client("revoked")).getStatusCode().value());}
    @Test void exhaustedQuotaReturns429AndHeaders(){MongoTemplate mongo=mock(MongoTemplate.class);GatewayController gateway=new GatewayController(mongo,"administrator");when(mongo.findById(anyString(),eq(Document.class),eq(GatewayController.KEYS))).thenReturn(new Document("_id","id").append("active",true).append("limit",5));when(mongo.findAndModify(any(Query.class),any(Update.class),any(FindAndModifyOptions.class),eq(Document.class),eq(GatewayController.COUNTERS))).thenReturn(new Document("count",6));var response=gateway.proxy("key","catalog","GET",null,8080);assertEquals(429,response.getStatusCode().value());assertEquals("0",response.getHeaders().getFirst("X-RateLimit-Remaining"));assertNotNull(response.getHeaders().getFirst("Retry-After"));}
    @Test void administratorAuthEnforced(){GatewayController gateway=new GatewayController(mock(MongoTemplate.class),"administrator");assertThrows(ResponseStatusException.class,()->gateway.requireAdmin("incorrect"));assertDoesNotThrow(()->gateway.requireAdmin("administrator"));}
}
