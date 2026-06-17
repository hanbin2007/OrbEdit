package com.orbedit.structure;

import java.io.File;

/** Holds the resolved blueprints directory (set once in CommonProxy.preInit). */
public final class Blueprints {
    /** &lt;run-dir&gt;/orbedit/blueprints — assigned at preInit on both sides. */
    public static File DIR;

    private Blueprints() {}
}
