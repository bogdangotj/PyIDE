package ru.pyide;

import java.io.File;

/**
 * Makes or applies a PyIDE patch on a computer.
 *
 * Compile and run:
 *   javac -d tools/build app/src/main/java/ru/pyide/Patch.java tools/PatchTool.java
 *   java -cp tools/build ru.pyide.PatchTool diff old.apk new.apk PyIDE-patch-1.9.0-to-2.0.0.patch
 *   java -cp tools/build ru.pyide.PatchTool apply old.apk patch.patch rebuilt.apk
 *
 * Upload the patch asset to the GitHub release of the NEW version, for example
 * PyIDE-patch-1.9.0-to-2.0.0.patch on release v2.0.0. PyIDE applies the patches
 * one by one from the installed version to the latest release.
 */
public final class PatchTool {
    private PatchTool() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 4 || !("diff".equals(args[0]) || "apply".equals(args[0]))) {
            System.out.println("usage: PatchTool diff|apply <old.apk> <patch|new.apk> <out>");
            System.exit(1);
        }
        File first = new File(args[1]);
        File second = new File(args[2]);
        File out = new File(args[3]);
        if ("diff".equals(args[0])) {
            Patch.diff(first, second, out);
            System.out.println("patch: " + out.length() + " bytes");
        } else {
            Patch.apply(first, second, out);
            System.out.println("apk: " + out.length() + " bytes");
        }
    }
}
