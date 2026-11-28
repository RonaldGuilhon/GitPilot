package com.gitpilot.util;

import com.gitpilot.model.CommitInfo;

import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Calcula as faixas (lanes) e as conexões entre commits para o grafo do histórico.
 *
 * <p>A lista de commits vem do {@code git log}, do mais novo para o mais antigo.
 * Cada commit ocupa uma faixa; o primeiro pai herda a faixa atual e os pais
 * restantes recebem novas faixas. As cores são estáveis por faixa.</p>
 */
public final class CommitGraph {

    private static final Color[] COLORS = {
            Color.web("#4c8bf5"), Color.web("#e0a030"), Color.web("#4caf50"),
            Color.web("#d870d8"), Color.web("#8ab4f8"), Color.web("#f2545b"),
            Color.web("#2fb3a3"), Color.web("#b58cf5")
    };

    private final Map<String, Integer> lanes = new HashMap<>();
    private final Map<String, List<Integer>> parentLanes = new HashMap<>();
    private final Set<String> withChild = new HashSet<>();
    private int laneCount;

    private CommitGraph() {
    }

    /** Monta o grafo a partir da lista completa de commits (sem filtro). */
    public static CommitGraph build(List<CommitInfo> commits) {
        CommitGraph graph = new CommitGraph();
        if (commits == null || commits.isEmpty()) {
            return graph;
        }

        Map<String, Integer> position = new HashMap<>();
        for (int i = 0; i < commits.size(); i++) {
            position.put(commits.get(i).getHash(), i);
        }

        // Faixa reservada para o commit que ainda vai aparecer nas próximas linhas.
        Map<Integer, String> pending = new TreeMap<>();

        for (CommitInfo commit : commits) {
            String hash = commit.getHash();
            int lane = laneOf(pending, hash);
            if (lane < 0) {
                lane = firstFree(pending.keySet());
            }
            pending.remove(lane);
            graph.lanes.put(hash, lane);
            graph.laneCount = Math.max(graph.laneCount, lane + 1);

            for (String parent : commit.getParents()) {
                if (position.containsKey(parent)) {
                    graph.withChild.add(parent);
                }
            }

            boolean firstParent = true;
            for (String parent : commit.getParents()) {
                if (!position.containsKey(parent)) {
                    continue; // pai fora do recorte do histórico
                }
                int parentLane = laneOf(pending, parent);
                if (parentLane < 0) {
                    parentLane = firstParent ? lane : firstFree(pending.keySet());
                }
                pending.put(parentLane, parent);
                graph.laneCount = Math.max(graph.laneCount, parentLane + 1);
                List<Integer> list = graph.parentLanes.get(hash);
                if (list == null) {
                    list = new ArrayList<>();
                    graph.parentLanes.put(hash, list);
                }
                if (!list.contains(parentLane)) {
                    list.add(parentLane);
                }
                firstParent = false;
            }
        }
        return graph;
    }

    private static int laneOf(Map<Integer, String> pending, String hash) {
        for (Map.Entry<Integer, String> e : pending.entrySet()) {
            if (e.getValue().equals(hash)) {
                return e.getKey();
            }
        }
        return -1;
    }

    private static int firstFree(Set<Integer> used) {
        int lane = 0;
        while (used.contains(lane)) {
            lane++;
        }
        return lane;
    }

    /** Faixa do commit, ou 0 se ele não estiver no grafo. */
    public int lane(String hash) {
        Integer value = lanes.get(hash);
        return value == null ? 0 : value;
    }

    /** Faixas dos pais presentes no histórico carregado. */
    public List<Integer> parentLanes(String hash) {
        List<Integer> list = parentLanes.get(hash);
        return list == null ? Collections.<Integer>emptyList() : list;
    }

    /** Indica se algum commit carregado tem este commit como pai. */
    public boolean hasChild(String hash) {
        return withChild.contains(hash);
    }

    public int laneCount() {
        return laneCount;
    }

    public Color color(int lane) {
        return COLORS[Math.abs(lane) % COLORS.length];
    }
}
