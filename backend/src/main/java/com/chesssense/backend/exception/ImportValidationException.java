package com.chesssense.backend.exception;

import java.util.List;

/** An import file has problems; nothing was imported (HTTP 400 with every problem listed). */
public class ImportValidationException extends RuntimeException {

    private final List<String> problems;

    public ImportValidationException(List<String> problems) {
        super(problems.size() + " problem(s) found, nothing was imported");
        this.problems = List.copyOf(problems);
    }

    public List<String> problems() {
        return problems;
    }
}
