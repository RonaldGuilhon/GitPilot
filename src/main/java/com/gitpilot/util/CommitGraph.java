package com.gitpilot.util;

import com.gitpilot.model.CommitInfo;

import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Calcula as faixas (lanes) e as ligações entre commits para o grafo do histórico.
 *
 * <p>A lista vem do {@code git log}, do mais novo para o mais antigo. Para cada linha
 * o grafo informa: as faixas que apenas atravessam a linha (ramos paralelos), a faixa
 * do próprio commit e as faixas dos pais. Com isso o desenho usa sempre as bordas
 * superior e inferior da linha, o que produz linhas contínuas entre as linhas da
 * tabela, como no grafo de commits do VS Code.</p>
 */
public final class CommitGraph {

    /** Distância horizontal entre faixas, em pixels. */
    public static final double LANE_GAP = 16;
    /** Deslocamento horizontal da primeira faixa, em pixels. */
    public static final double LANE_ORIGIN = 13;

    private static final Color[] COLORS = {
            Color.web("#4c8bf5"), Color.web("#e0a030"), Color.web("#4caf50"),
            Color.web("#d870d8"), Color.web("#f2545b"), Color.web("#2fb3a3"),
            Color.web("#b58cf5"), Color.web("#7ec8e3")
    };

    /** Dados de desenho de uma linha do histórico. */
    public static final class Row {

        private final int lane;
        private final boolean incoming;
        private final List<Integer> passThrough;
        private final List<Integer> parents;

        Row(int lane, boolean incoming, List<Integer> passThrough, List<Integer> parents) {
            this.lane = lane;
            this.incoming = incoming;
            this.passThrough = passThrough;
            this.parents = parents;
        }

        /** Faixa ocupada pelo commit. */
        public int lane() {
            return lane;
        }

        /** Indica se existe linha vinda de cima (o commit tem filho no histórico carregado). */
        public boolean hasIncoming() {
            return incoming;
        }

        /** Faixas de outros ramos que atravessam a linha de cima a baixo. */
        public List<Integer> passThroughLanes() {
            return passThrough;
        }

        /** Faixas dos pais: a primeira continua a faixa do commit, as demais abrem novos ramos. */
        public List<Integer> parentLanes() {
            return parents;
        }
    }

    private final Map<String, Row> rows = new HashMap<>();
    private int laneCount;

    private CommitGraph() {
    }

    /** Monta o grafo a partir da lista de commits exibida (mais novo para o mais antigo). */
    public static CommitGraph build(List<CommitInfo> commits) {
        CommitGraph graph = new CommitGraph();
        if (commits == null || commits.isEmpty()) {
            return graph;
        }

        Set<String> known = new HashSet<>();
        for (CommitInfo commit : commits) {
            known.add(commit.getHash());
        }

        // Cada posição guarda o hash que ainda deve aparecer naquela faixa (null = livre).
        List<String> slots = new ArrayList<>();

        for (CommitInfo commit : commits) {
            String hash = commit.getHash();

            List<Integer> incoming = new ArrayList<>();
            for (int i = 0; i < slots.size(); i++) {
                if (slots.get(i) != null) {
                    incoming.add(i);
                }
            }

            int lane = slots.indexOf(hash);
            boolean hasIncoming = lane >= 0;
            if (!hasIncoming) {
                lane = firstFree(slots);
            }
            while (slots.size() <= lane) {
                slots.add(null);
            }
            slots.set(lane, null); // consumido; o primeiro pai pode retomar a faixa

            List<Integer> parentLanes = new ArrayList<>();
            boolean firstParent = true;
            for (String parent : commit.getParents()) {
                if (!known.contains(parent)) {
                    continue; // pai fora do recorte do histórico
                }
                int parentLane = slots.indexOf(parent);
                if (parentLane < 0) {
                    parentLane = firstParent ? lane : firstFree(slots);
                }
                while (slots.size() <= parentLane) {
                    slots.add(null);
                }
                slots.set(parentLane, parent);
                if (!parentLanes.contains(parentLane)) {
                    parentLanes.add(parentLane);
                }
                firstParent = false;
            }

            List<Integer> passThrough = new ArrayList<>();
            for (Integer other : incoming) {
                if (other != lane) {
                    passThrough.add(other);
                }
            }

            graph.rows.put(hash, new Row(lane, hasIncoming, passThrough, parentLanes));
            graph.laneCount = Math.max(graph.laneCount, lane + 1);
            for (Integer other : passThrough) {
                graph.laneCount = Math.max(graph.laneCount, other + 1);
            }
            for (Integer other : parentLanes) {
                graph.laneCount = Math.max(graph.laneCount, other + 1);
            }
        }
        return graph;
    }

    private static int firstFree(List<String> slots) {
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i) == null) {
                return i;
            }
        }
        return slots.size();
    }

    /** Dados de desenho do commit, ou {@code null} se ele não estiver no grafo. */
    public Row row(String hash) {
        return rows.get(hash);
    }

    public int laneCount() {
        return laneCount;
    }

    /** Largura necessária para desenhar todas as faixas, em pixels. */
    public double width() {
        return LANE_ORIGIN * 2 + Math.max(0, laneCount - 1) * LANE_GAP;
    }

    /** Posição horizontal central de uma faixa. */
    public static double laneX(int lane) {
        return LANE_ORIGIN + lane * LANE_GAP;
    }

    public static Color color(int lane) {
        return COLORS[Math.abs(lane) % COLORS.length];
    }
}
