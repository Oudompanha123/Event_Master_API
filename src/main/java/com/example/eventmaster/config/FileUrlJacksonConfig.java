package com.example.eventmaster.config;

import com.example.eventmaster.util.FileUrls;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.BeanDescription;
import com.fasterxml.jackson.databind.DeserializationConfig;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.Module;
import com.fasterxml.jackson.databind.SerializationConfig;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.deser.BeanDeserializerBuilder;
import com.fasterxml.jackson.databind.deser.BeanDeserializerModifier;
import com.fasterxml.jackson.databind.deser.SettableBeanProperty;
import com.fasterxml.jackson.databind.deser.std.StdDeserializer;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.BeanPropertyWriter;
import com.fasterxml.jackson.databind.ser.BeanSerializerModifier;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Applies {@link FileUrls} to every JSON field that holds a link to an uploaded file, in both
 * directions: requests are stored host-independent, responses get absolute public URLs.
 * Spring Boot registers {@link Module} beans with its ObjectMapper automatically.
 */
@Configuration
public class FileUrlJacksonConfig {

    /** String properties that hold file links (event posters, member pictures, logos, uploads). */
    static final Set<String> FILE_FIELDS = Set.of("poster", "picture", "logo", "fileUrl");

    @Bean
    public Module fileUrlModule(FileUrls fileUrls) {
        return module(fileUrls);
    }

    /** The module itself; also used directly by tests. */
    public static SimpleModule module(FileUrls fileUrls) {
        // typed as Object because BeanPropertyWriter.assignSerializer takes JsonSerializer<Object>;
        // it is only assigned to String properties (see isFileField)
        StdSerializer<Object> toPublic = new StdSerializer<>(Object.class) {
            @Override
            public void serialize(Object value, JsonGenerator gen, SerializerProvider provider) throws IOException {
                gen.writeString(fileUrls.toPublic((String) value));
            }
        };
        StdDeserializer<String> toStored = new StdDeserializer<>(String.class) {
            @Override
            public String deserialize(JsonParser parser, DeserializationContext ctx) throws IOException {
                return fileUrls.toStored(parser.getValueAsString());
            }
        };

        SimpleModule module = new SimpleModule("file-urls");
        module.setSerializerModifier(new BeanSerializerModifier() {
            @Override
            public List<BeanPropertyWriter> changeProperties(SerializationConfig config, BeanDescription bean,
                                                             List<BeanPropertyWriter> properties) {
                for (BeanPropertyWriter writer : properties) {
                    if (isFileField(writer.getName(), writer.getType().getRawClass())) {
                        writer.assignSerializer(toPublic);
                    }
                }
                return properties;
            }
        });
        module.setDeserializerModifier(new BeanDeserializerModifier() {
            @Override
            public BeanDeserializerBuilder updateBuilder(DeserializationConfig config, BeanDescription bean,
                                                         BeanDeserializerBuilder builder) {
                List<SettableBeanProperty> matches = new ArrayList<>();
                builder.getProperties().forEachRemaining(p -> {
                    if (isFileField(p.getName(), p.getType().getRawClass())) matches.add(p);
                });
                for (SettableBeanProperty p : matches) {
                    builder.addOrReplaceProperty(p.withValueDeserializer(toStored), true);
                }
                return builder;
            }
        });
        return module;
    }

    private static boolean isFileField(String name, Class<?> type) {
        return type == String.class && FILE_FIELDS.contains(name);
    }
}
