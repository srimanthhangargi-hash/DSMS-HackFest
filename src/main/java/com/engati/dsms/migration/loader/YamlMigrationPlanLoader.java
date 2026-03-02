package com.engati.dsms.migration.loader;

import com.engati.dsms.migration.model.MigrationPlan;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
public class YamlMigrationPlanLoader implements MigrationPlanLoader {

    private static final String LOCATION_PATTERN = "classpath*:dsms/migrations/*.yaml";
    private final ObjectMapper mapper = new ObjectMapper(new YAMLFactory());

    @Override
    public List<MigrationPlan> loadAll() {
        try {
            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources(LOCATION_PATTERN);
            List<Resource> sorted = new ArrayList<>(List.of(resources));
            sorted.sort(Comparator.comparing(this::safeName));

            List<MigrationPlan> plans = new ArrayList<>();
            for (Resource resource : sorted) {
                plans.add(readPlan(resource));
            }
            return List.copyOf(plans);
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to load migration files", ex);
        }
    }

    private MigrationPlan readPlan(Resource resource) {
        try (InputStream input = resource.getInputStream()) {
            return mapper.readValue(input, MigrationPlan.class);
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to parse migration file: " + safeName(resource), ex);
        }
    }

    private String safeName(Resource resource) {
        try {
            return resource.getFilename() == null ? resource.getDescription() : resource.getFilename();
        } catch (Exception ex) {
            return resource.getDescription();
        }
    }
}
