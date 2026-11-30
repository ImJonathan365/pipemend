package com.pipemend.pipeline.samples;

/** No listed sample with the requested name (AC-03.2): 404 SAMPLE_NOT_FOUND. */
public class SampleNotFoundException extends RuntimeException {

    public SampleNotFoundException(String name) {
        super("No sample named '" + name + "'.");
    }
}
