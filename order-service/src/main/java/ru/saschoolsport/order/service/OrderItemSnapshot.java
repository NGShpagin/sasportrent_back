package ru.saschoolsport.order.service;

import ru.saschoolsport.order.dto.CatalogItemDto;

import java.math.BigDecimal;
import java.util.Map;

final class OrderItemSnapshot {

    private OrderItemSnapshot() {
    }

    static CatalogItemDto toCatalogItem(Map<String, Object> include) {
        if (include == null || include.isEmpty()) {
            return new CatalogItemDto(null, null, null);
        }
        return new CatalogItemDto(
                textValue(include),
                decimalValue(include),
                imageLinkValue(include));
    }

    static boolean hasStoredImageLink(Map<String, Object> include) {
        return include != null && (include.containsKey("imageLink") || include.containsKey("image_link"));
    }

    private static String imageLinkValue(Map<String, Object> include) {
        if (include == null) {
            return null;
        }
        for (String key : new String[]{"imageLink", "image_link"}) {
            Object value = include.get(key);
            if (value != null && !value.toString().isBlank()) {
                return value.toString();
            }
        }
        return null;
    }

    private static String textValue(Map<String, Object> include) {
        for (String key : new String[]{"itemName", "item_name"}) {
            Object value = include.get(key);
            if (value != null) {
                return value.toString();
            }
        }
        return null;
    }

    static BigDecimal decimalValue(Map<String, Object> include) {
        for (String key : new String[]{"pricePerHour", "price_per_hour"}) {
            Object value = include.get(key);
            if (value instanceof BigDecimal decimal) {
                return decimal;
            }
            if (value instanceof Number number) {
                return new BigDecimal(number.toString());
            }
            if (value instanceof String text && !text.isBlank()) {
                return new BigDecimal(text);
            }
        }
        return null;
    }
}
