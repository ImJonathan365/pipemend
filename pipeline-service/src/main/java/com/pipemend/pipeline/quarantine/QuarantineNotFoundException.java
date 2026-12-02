package com.pipemend.pipeline.quarantine;

/** No quarantined record with the requested id (docs/06 B.4): 404 QUARANTINE_NOT_FOUND. */
public class QuarantineNotFoundException extends RuntimeException {

    public QuarantineNotFoundException(long id) {
        super("No quarantined record with id " + id + ".");
    }
}
