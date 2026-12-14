package ru.saschoolsport.order.service;

import feign.FeignException;
import jakarta.persistence.EntityExistsException;
import ru.saschoolsport.order.exception.UnresolvedReferenceException;

final class OrderDownstream {

    private OrderDownstream() {
    }

    static RuntimeException translate(RuntimeException ex) {
        if (ex instanceof FeignException feign) {
            return translateFeign(feign);
        }
        return ex;
    }

    private static RuntimeException translateFeign(FeignException ex) {
        String message = downstreamMessage(ex);
        if (ex.status() == 404) {
            return new UnresolvedReferenceException(message);
        }
        if (ex.status() == 409) {
            if (isUnresolvedReference(ex)) {
                return new UnresolvedReferenceException(message);
            }
            return new EntityExistsException(message);
        }
        if (ex.status() >= 400 && ex.status() < 500) {
            return new IllegalArgumentException(message);
        }
        return ex;
    }

    private static boolean isUnresolvedReference(FeignException ex) {
        String body = ex.contentUTF8();
        return body != null && body.contains("\"Unresolved reference\"");
    }

    private static String downstreamMessage(FeignException ex) {
        String body = ex.contentUTF8();
        if (body == null || body.isBlank()) {
            return "Downstream service rejected the request";
        }
        int key = body.indexOf("\"message\"");
        if (key >= 0) {
            int colon = body.indexOf(':', key);
            int start = colon < 0 ? -1 : body.indexOf('"', colon + 1);
            int end = start < 0 ? -1 : body.indexOf('"', start + 1);
            if (start >= 0 && end > start) {
                return body.substring(start + 1, end);
            }
        }
        return body;
    }

    static <T> T call(java.util.function.Supplier<T> call) {
        try {
            return call.get();
        } catch (FeignException ex) {
            throw translateFeign(ex);
        }
    }
}
