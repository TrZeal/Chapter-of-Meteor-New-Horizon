package com.cmnh.curvymagic;

import java.util.Map;

/**
 * Default pipe definitions injected into Curvy Pipes' YAML config if not already
 * defined by the user in config/curvy_pipes.yaml, plus tooltip rate metadata.
 */
public final class MagicPipeConfig {
    public record PipeInfo(boolean isMana, String displayRate) {}

    public static final Map<String, PipeInfo> PIPE_INFO = Map.ofEntries(
        Map.entry("tiny_mana_pipe", new PipeInfo(true, "100")),
        Map.entry("small_mana_pipe", new PipeInfo(true, "500")),
        Map.entry("medium_mana_pipe", new PipeInfo(true, "2,500")),
        Map.entry("large_mana_pipe", new PipeInfo(true, "10,000")),
        Map.entry("huge_mana_pipe", new PipeInfo(true, "50,000")),
        Map.entry("tiny_source_pipe", new PipeInfo(false, "25")),
        Map.entry("small_source_pipe", new PipeInfo(false, "100")),
        Map.entry("medium_source_pipe", new PipeInfo(false, "500")),
        Map.entry("large_source_pipe", new PipeInfo(false, "2,000")),
        Map.entry("huge_source_pipe", new PipeInfo(false, "10,000"))
    );

    private static final String MANA_YAML_BLOCK = """
          # Curvy Magic: Botania Mana Pipes (1 mB = 1 Mana)
          - { id: tiny_mana_pipe, name: Tiny Mana Pipe, texture: curvy_magic:block/tiny_mana_pipe, diameter: 0.1, variant: { Fluid: { rate: 100. } } }
          - { id: small_mana_pipe, name: Small Mana Pipe, texture: curvy_magic:block/small_mana_pipe, diameter: 0.2, variant: { Fluid: { rate: 500. } } }
          - { id: medium_mana_pipe, name: Medium Mana Pipe, texture: curvy_magic:block/mana_pipe, diameter: 0.4, variant: { Fluid: { rate: 2500. } } }
          - { id: large_mana_pipe, name: Large Mana Pipe, texture: curvy_magic:block/mana_pipe, diameter: 0.8, variant: { Fluid: { rate: 10000. } } }
          - { id: huge_mana_pipe, name: Huge Mana Pipe, texture: curvy_magic:block/huge_mana_pipe, diameter: 1.6, variant: { Fluid: { rate: 50000. } } }
        """;

    private static final String SOURCE_YAML_BLOCK = """
          # Curvy Magic: Ars Nouveau Source Pipes (1 mB = 1 Source)
          - { id: tiny_source_pipe, name: Tiny Source Pipe, texture: curvy_magic:block/tiny_source_pipe, diameter: 0.1, variant: { Fluid: { rate: 25. } } }
          - { id: small_source_pipe, name: Small Source Pipe, texture: curvy_magic:block/small_source_pipe, diameter: 0.2, variant: { Fluid: { rate: 100. } } }
          - { id: medium_source_pipe, name: Medium Source Pipe, texture: curvy_magic:block/source_pipe, diameter: 0.4, variant: { Fluid: { rate: 500. } } }
          - { id: large_source_pipe, name: Large Source Pipe, texture: curvy_magic:block/source_pipe, diameter: 0.8, variant: { Fluid: { rate: 2000. } } }
          - { id: huge_source_pipe, name: Huge Source Pipe, texture: curvy_magic:block/huge_source_pipe, diameter: 1.6, variant: { Fluid: { rate: 10000. } } }
        """;

    private MagicPipeConfig() {}

    public static String ensureMagicPipesPresent(String yaml) {
        if (yaml == null || yaml.isEmpty()) {
            return yaml;
        }
        boolean hasMana = yaml.contains("small_mana_pipe");
        boolean hasSource = yaml.contains("small_source_pipe");
        if (hasMana && hasSource) {
            return yaml;
        }

        StringBuilder inject = new StringBuilder();
        if (!hasMana) {
            inject.append(MANA_YAML_BLOCK);
        }
        if (!hasSource) {
            inject.append(SOURCE_YAML_BLOCK);
        }

        int idx = findPipeTypesHeader(yaml);
        if (idx >= 0) {
            int lineEnd = yaml.indexOf('\n', idx);
            if (lineEnd < 0) {
                return yaml + "\n" + inject;
            }
            return yaml.substring(0, lineEnd + 1) + inject + yaml.substring(lineEnd + 1);
        }
        // No pipe_types section present at all — append a new one cleanly.
        return yaml + "\npipe_types:\n" + inject;
    }

    private static int findPipeTypesHeader(String yaml) {
        int pos = 0;
        int len = yaml.length();
        while (pos < len) {
            int nl = yaml.indexOf('\n', pos);
            int end = nl < 0 ? len : nl;
            String line = yaml.substring(pos, end).trim();
            if (line.equals("pipe_types:") || line.startsWith("pipe_types: #")) {
                return pos;
            }
            if (nl < 0) break;
            pos = nl + 1;
        }
        return -1;
    }
}
