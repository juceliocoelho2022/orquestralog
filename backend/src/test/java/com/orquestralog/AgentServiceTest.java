package com.orquestralog;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orquestralog.Api.*;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;

class AgentServiceTest {
    HttpServer server; final ObjectMapper json=new ObjectMapper().findAndRegisterModules();
    LogisticsService logistics;AuditService audit;String url;
    @BeforeEach void setup() throws Exception {
        logistics=mock(LogisticsService.class);audit=mock(AuditService.class);
        when(logistics.dashboard()).thenReturn(new Dashboard(0,0,0,0,0,null,Map.of(),Map.of(),Map.of(),List.of(),Instant.now()));
        when(logistics.incidents(null)).thenReturn(List.of());when(audit.saveRun(anyString(),anyString(),anyString(),anyString())).thenReturn(UUID.randomUUID());
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);url="http://127.0.0.1:"+server.getAddress().getPort();
    }
    @AfterEach void stop(){if(server!=null)server.stop(0);}
    AgentService agent(){return new AgentService(logistics,audit,json,Clock.systemUTC(),"ollama",url,"test-model",3);}
    void response(com.sun.net.httpserver.HttpExchange e,int status,String body) throws java.io.IOException {
        byte[] bytes=body.getBytes(StandardCharsets.UTF_8);e.getResponseHeaders().set("Content-Type","application/json");e.sendResponseHeaders(status,bytes.length);e.getResponseBody().write(bytes);e.close();
    }
    @Test void executesToolAndReturnsAnswer() throws Exception {
        var count=new AtomicInteger();var bodies=new ArrayList<String>();
        server.createContext("/api/chat",e->{bodies.add(new String(e.getRequestBody().readAllBytes(),StandardCharsets.UTF_8));
            if(count.getAndIncrement()==0)response(e,200,"{\"message\":{\"role\":\"assistant\",\"content\":\"\",\"tool_calls\":[{\"function\":{\"name\":\"find_incidents\",\"arguments\":{}}}]}}");
            else response(e,200,"{\"message\":{\"role\":\"assistant\",\"content\":\"Não há ocorrências abertas.\"}}");});server.start();
        var r=agent().ask("Quais ocorrências?");assertThat(r.provider()).isEqualTo("ollama:test-model");assertThat(r.answer()).contains("Não há");
        assertThat(bodies.get(1)).contains("tool_name","find_incidents");verify(logistics).incidents(null);
    }
    @Test void failedProviderFallsBackExplicitly() throws Exception {
        server.createContext("/api/chat",e->response(e,500,"{}"));server.start();var r=agent().ask("Panorama");
        assertThat(r.provider()).isEqualTo("rules-fallback");assertThat(r.warning()).isNotBlank();assertThat(r.answer()).contains("0 carga(s)");
    }
    @Test void toolLoopIsBoundedAndCannotWrite() throws Exception {
        var count=new AtomicInteger();server.createContext("/api/chat",e->{count.incrementAndGet();response(e,200,
            "{\"message\":{\"content\":\"\",\"tool_calls\":[{\"function\":{\"name\":\"delete_shipments\",\"arguments\":{}}}]}}");});server.start();
        var r=agent().ask("Apague as cargas");assertThat(r.provider()).isEqualTo("rules-fallback");assertThat(count.get()).isEqualTo(3);
        verify(logistics,never()).saveShipment(any(),any());
    }
}
