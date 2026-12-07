package io.sag.seed;

import io.sag.model.ArchitectureModel;
import io.sag.storage.ModelService;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Au premier démarrage (aucun modèle), importe le modèle d'exemple pour illustrer toutes les notions. */
@Component
public class ExampleSeeder implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(ExampleSeeder.class);

    private final ModelService service;
    private final JsonMapper mapper;
    private final boolean enabled;

    public ExampleSeeder(ModelService service, JsonMapper mapper, @Value("${sag.seed-example:true}") boolean enabled) {
        this.service = service;
        this.mapper = mapper;
        this.enabled = enabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled || !service.isEmpty()) {
            return;
        }
        try (InputStream in = new ClassPathResource("examples/ecommerce.json").getInputStream()) {
            ArchitectureModel example = mapper.readValue(in, ArchitectureModel.class);
            service.importAs(example.id(), example);
            LOG.info("Modèle d'exemple « {} » créé.", example.name());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
