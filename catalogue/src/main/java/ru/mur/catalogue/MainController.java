package ru.mur.catalogue;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URLEncoder;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class MainController {

    private static final String YANDEX_API_KEY = "64611a80-0e38-4001-897e-686f360595e0"; // получите на yandex.ru/dev/weather/
    private static final String YANDEX_API_URL = "https://api.weather.yandex.ru/v2/forecast";

    private final RestTemplate restTemplate;

    public MainController(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @GetMapping("/weather/{city}")
    public ResponseEntity<?> getWeather(@PathVariable String city) {
        try {
            // Сначала получаем координаты по названию города
            double[] coordinates = getCoordinatesByCity(city);
            // Правильный URL для Яндекс Погоды API v2
            String url = String.format("%s?lat=%s&lon=%s&lang=ru_RU&limit=2",
                YANDEX_API_URL, coordinates[0], coordinates[1]);

            HttpHeaders headers = new HttpHeaders();
            // Для API v2 используется заголовок X-Yandex-API-Key (не X-Yandex-Weather-Key)
            headers.set("X-Yandex-API-Key", YANDEX_API_KEY);
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<String> entity = new HttpEntity<>(headers);

            ResponseEntity<String> response = restTemplate.exchange(
                url, HttpMethod.GET, entity, String.class);

            // Добавьте логирование для отладки
            System.out.println("Response status: " + response.getStatusCode());
            System.out.println("Response body: " + response.getBody());

            if (response.getStatusCode() == HttpStatus.OK) {
                ObjectMapper mapper = new ObjectMapper();
                JsonNode weatherData = mapper.readTree(response.getBody());

                // Проверяем структуру ответа
                if (weatherData.has("fact")) {
                    JsonNode fact = weatherData.path("fact");

                    Map<String, Object> result = new HashMap<>();
                    result.put("city", city);
                    result.put("temperature", fact.path("temp").asDouble());
                    result.put("feels_like", fact.path("feels_like").asDouble());
                    result.put("humidity", fact.path("humidity").asInt());
                    result.put("pressure", fact.path("pressure_mm").asInt());
                    result.put("condition", translateCondition(fact.path("condition").asText()));
                    result.put("wind_speed", fact.path("wind_speed").asDouble());
                    result.put("wind_dir", fact.path("wind_dir").asText());

                    return ResponseEntity.ok(result);
                } else {
                    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body("Неверный формат ответа от Яндекс Погоды: " + response.getBody());
                }
            }

            return ResponseEntity.status(response.getStatusCode())
                .body("Ошибка при запросе к Яндекс Погоде: " + response.getBody());

        } catch (Exception e) {
            e.printStackTrace(); // Добавьте для отладки
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body("Ошибка при получении данных о погоде: " + e.getMessage() +
                    "\nПричина: " + e.getCause());
        }
    }

    private double[] getCoordinatesByCity(String city) throws Exception {
        String geoUrl = "https://nominatim.openstreetmap.org/search";

        HttpHeaders headers = new HttpHeaders();
        headers.set("User-Agent", "WeatherApp/1.0 (ozis2604@gmail.com)");
        headers.set("Accept-Language", "ru");

        HttpEntity<String> entity = new HttpEntity<>(headers);

        // Строим URL правильно
        String url = UriComponentsBuilder.fromHttpUrl(geoUrl)
            .queryParam("q", city)  // не кодируем вручную!
            .queryParam("format", "json")
            .queryParam("limit", "1")
            .queryParam("accept-language", "ru")
            .build()
            .toUriString();

        Thread.sleep(1000);

        ResponseEntity<String> response = restTemplate.exchange(
            url, HttpMethod.GET, entity, String.class);

        ObjectMapper mapper = new ObjectMapper();
        JsonNode geoData = mapper.readTree(response.getBody());

        if (geoData.isArray() && geoData.size() > 0) {
            JsonNode firstResult = geoData.get(0);
            double lat = firstResult.path("lat").asDouble();
            double lon = firstResult.path("lon").asDouble();

            return new double[]{lat, lon};
        } else {
            throw new Exception("Город '" + city + "' не найден. Проверьте правильность написания.");
        }
    }

    private String translateCondition(String condition) {
        switch (condition) {
            case "clear":
                return "ясно";
            case "partly-cloudy":
                return "малооблачно";
            case "cloudy":
                return "облачно с прояснениями";
            case "overcast":
                return "пасмурно";
            case "drizzle":
                return "морось";
            case "light-rain":
                return "небольшой дождь";
            case "rain":
                return "дождь";
            case "moderate-rain":
                return "умеренно сильный дождь";
            case "heavy-rain":
                return "сильный дождь";
            case "continuous-heavy-rain":
                return "длительный сильный дождь";
            case "showers":
                return "ливень";
            case "wet-snow":
                return "дождь со снегом";
            case "light-snow":
                return "небольшой снег";
            case "snow":
                return "снег";
            case "snow-showers":
                return "снегопад";
            case "hail":
                return "град";
            case "thunderstorm":
                return "гроза";
            case "thunderstorm-with-rain":
                return "дождь с грозой";
            case "thunderstorm-with-hail":
                return "гроза с градом";
            default:
                return condition;
        }
    }
}
