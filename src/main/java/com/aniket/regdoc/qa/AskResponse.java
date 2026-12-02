package com.aniket.regdoc.qa;

import java.util.List;

public record AskResponse(String answer, List<Source> sources, long latencyMs) {

    /**
     * One retrieved passage the answer may cite as [ref].
     */
    public record Source(int ref, String file, Object page, Double score, String snippet) {
    }
}
