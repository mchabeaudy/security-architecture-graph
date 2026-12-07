package io.sag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ApiIntegrationTest {
    @TempDir
    static Path dataDir;

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry registry) {
        registry.add("sag.storage.dir", () -> dataDir.toString());
    }

    @Autowired
    MockMvc mvc;

    @Test
    void seedsTheExampleModelWhichIsValidAndAnalysable() throws Exception {
        mvc.perform(get("/api/models"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem("exemple-ecommerce")));
        mvc.perform(get("/api/models/exemple-ecommerce/validation"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/models/exemple-ecommerce"))
                .andExpect(jsonPath("$.components[*].layout", everyItem(notNullValue())))
                .andExpect(jsonPath("$.zones[*].layout.width", everyItem(notNullValue())));
        mvc.perform(get("/api/models/exemple-ecommerce/analysis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.findings[*].code", hasItem("SENSITIVE_DATA_UNENCRYPTED")))
                .andExpect(jsonPath("$.flows[?(@.flowId == 'f-payment-psp')].scope", hasItem("EXTERNAL")))
                .andExpect(jsonPath("$.flows[?(@.flowId == 'f-order-db')].scope", hasItem("INTERNAL")));
    }

    @Test
    void agentCanPopulateAModelWithABatchUsingNameReferences() throws Exception {
        mvc.perform(json(post("/api/models"), """
                {"id": "agent-test", "name": "Agent test", "context": {"purpose": "Tester"}}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("agent-test"))
                .andExpect(jsonPath("$.revision").value(1));

        mvc.perform(json(post("/api/models/agent-test/batch"), """
                {
                  "dataObjects": [{"name": "Commande", "classification": "confidential", "category": "BUSINESS"}],
                  "zones": [{"id": "cloud", "name": "Cloud", "kind": "CLOUD_PROVIDER", "trustLevel": "TRUSTED"}],
                  "components": [
                    {"name": "Service Commandes", "type": "MICROSERVICE", "zoneId": "Cloud",
                     "dataUsages": [{"dataObjectId": "Commande", "role": "SOURCE_OF_TRUTH"}]},
                    {"id": "kafka", "name": "Kafka", "type": "MESSAGE_BROKER", "zoneId": "cloud"}
                  ],
                  "flows": [{"sourceId": "Service Commandes", "targetId": "kafka", "interaction": "ASYNC_EVENT",
                             "dataObjectIds": ["Commande"]}]
                }"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(2))
                .andExpect(jsonPath("$.components[0].id").value("service-commandes"))
                .andExpect(jsonPath("$.components[0].zoneId").value("cloud"))
                .andExpect(jsonPath("$.components[0].layout.x", notNullValue()))
                .andExpect(jsonPath("$.flows[0].sourceId").value("service-commandes"))
                .andExpect(jsonPath("$.flows[0].dataObjectIds[0]").value("commande"));

        // Fusion : seul le champ fourni change.
        mvc.perform(json(patch("/api/models/agent-test/components/kafka"), """
                {"technology": "Amazon MSK"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.technology").value("Amazon MSK"))
                .andExpect(jsonPath("$.zoneId").value("cloud"));

        // Référence inconnue : refus explicite, rien n'est écrit.
        mvc.perform(json(post("/api/models/agent-test/flows"), """
                {"sourceId": "kafka", "targetId": "inexistant"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.issues[0].field").value("targetId"));

        // Valeur d'énumération inconnue.
        mvc.perform(json(post("/api/models/agent-test/components"), """
                {"name": "X", "type": "TRUC"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("catalog")));

        // Suppression en cascade des flux.
        mvc.perform(delete("/api/models/agent-test/components/kafka")).andExpect(status().isNoContent());
        mvc.perform(get("/api/models/agent-test/flows")).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/models/agent-test/revision")).andExpect(jsonPath("$.revision").value(4));
    }

    @Test
    void deletingARootZoneReattachesItsContentToTheTop() throws Exception {
        mvc.perform(json(post("/api/models"), """
                {"id": "zones-test", "name": "Zones",
                 "zones": [{"id": "root", "name": "Root", "kind": "ON_PREMISE"},
                           {"id": "child", "name": "Child", "kind": "SUBNET", "parentId": "root"}],
                 "components": [{"id": "app", "name": "App", "type": "BACKEND_SERVICE", "zoneId": "root"}]}"""))
                .andExpect(status().isCreated());
        mvc.perform(json(post("/api/models/zones-test/batch"), """
                {"delete": {"zones": ["root"]}}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zones", hasSize(1)))
                .andExpect(jsonPath("$.zones[0].parentId").doesNotExist())
                .andExpect(jsonPath("$.components[0].zoneId").doesNotExist());
    }

    @Test
    void replaceWithStaleRevisionIsRejected() throws Exception {
        mvc.perform(json(post("/api/models"), """
                {"id": "conflict-test", "name": "Conflit"}""")).andExpect(status().isCreated());
        mvc.perform(json(patch("/api/models/conflict-test"), """
                {"description": "modifié par un agent"}""")).andExpect(jsonPath("$.revision").value(2));
        mvc.perform(json(put("/api/models/conflict-test"), """
                {"name": "Conflit", "revision": 1}"""))
                .andExpect(status().isConflict());
        mvc.perform(json(put("/api/models/conflict-test"), """
                {"name": "Conflit v2", "revision": 2}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(3));
    }

    @Test
    void exportsEveryFormat() throws Exception {
        String id = "exemple-ecommerce";
        mvc.perform(get("/api/models/" + id + "/export/bundle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.format").value("sag-document-bundle"))
                .andExpect(jsonPath("$.resolved.flows[0].source.name", notNullValue()))
                .andExpect(jsonPath("$.resolved.scenarios[0].steps[0].sentence", notNullValue()))
                .andExpect(jsonPath("$.diagrams.mermaid", containsString("flowchart")));
        mvc.perform(get("/api/models/" + id + "/export/markdown"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("## 5. Flux de données")));
        mvc.perform(get("/api/models/" + id + "/export/mermaid")).andExpect(content().string(containsString("subgraph")));
        mvc.perform(get("/api/models/" + id + "/export/plantuml")).andExpect(content().string(containsString("@enduml")));
        mvc.perform(get("/api/models/" + id + "/export/dot")).andExpect(content().string(containsString("cluster_")));
        mvc.perform(get("/api/models/" + id + "/export/nope")).andExpect(status().isBadRequest());

        mvc.perform(json(post("/api/models/" + id + "/snapshot"), """
                {"png": "data:image/png;base64,iVBORw0KGgo="}""")).andExpect(status().isOk());
        byte[] zip = mvc.perform(get("/api/models/" + id + "/export/zip"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        List<String> entries = new ArrayList<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                entries.add(entry.getName());
            }
        }
        assertThat(entries).contains("model.json", "document-bundle.json", "architecture.md", "diagram.mmd",
                "diagram.puml", "diagram.dot", "diagram.png");
    }

    @Test
    void discoveryEndpoints() throws Exception {
        mvc.perform(get("/api/guide")).andExpect(status().isOk()).andExpect(content().string(containsString("/batch")));
        mvc.perform(get("/api/catalog")).andExpect(jsonPath("$.componentTypes[*].value", hasItem("DATA_LAKE")));
        mvc.perform(get("/api/models/../etc")).andExpect(status().is4xxClientError());
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder json(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder builder, String body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
