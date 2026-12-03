package com.dbu.noncafe.cafe;

/**
 * Adapter for the existing Cafeteria Access System. ICT has NOT confirmed that such an API exists, so no real
 * implementation is invented here. Contract for any future adapter: blocking cafeteria access with the same idempotencyKey
 * twice must have the same effect as once, and `confirmed` must be true ONLY after the Cafe system confirmed it.
 */
public interface CafeAccessClient {
    record CafeResult(boolean confirmed, String externalRef) {}

    /** @throws com.dbu.noncafe.common.CafeUnavailableException when the Cafe system cannot be reached */
    CafeResult blockAccess(String studentId, String idempotencyKey);
}
