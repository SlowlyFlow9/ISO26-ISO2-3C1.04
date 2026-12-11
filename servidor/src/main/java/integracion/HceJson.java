package integracion;

import java.lang.reflect.Type;
import java.time.DateTimeException;
import java.time.LocalDateTime;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;

/** Formato JSON compartido con la HCE para los informes (CU46). */
final class HceJson {

    static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(LocalDateTime.class, new AdaptadorFecha())
            .create();

    private HceJson() {
    }

    private static final class AdaptadorFecha
            implements JsonSerializer<LocalDateTime>,
            JsonDeserializer<LocalDateTime> {

        @Override
        public JsonElement serialize(
                LocalDateTime fecha, Type tipo,
                JsonSerializationContext contexto) {
            return new JsonPrimitive(fecha.toString());
        }

        @Override
        public LocalDateTime deserialize(
                JsonElement json, Type tipo,
                JsonDeserializationContext contexto) {
            try {
                return LocalDateTime.parse(json.getAsString());
            } catch (DateTimeException | IllegalStateException
                    | UnsupportedOperationException e) {
                throw new JsonParseException("Fecha no válida", e);
            }
        }
    }
}
