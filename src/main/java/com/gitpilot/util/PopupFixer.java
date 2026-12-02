package com.gitpilot.util;

import javafx.application.Platform;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.PopupControl;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseEvent;
import javafx.stage.PopupWindow;
import javafx.stage.Screen;
import javafx.stage.Window;

import java.lang.reflect.Field;

/**
 * Mantém os popups do JavaFX (tooltips, listas de ComboBox e menus de contexto)
 * ancorados no controle que os abriu.
 *
 * <p>Ambientes Windows com escala de DPI ou múltiplos monitores podem fazer o
 * JavaFX 8 posicionar essas janelas secundárias no centro da tela, na tela
 * primária ou em uma posição antiga depois que a janela principal muda de
 * monitor. Este utilitário reposiciona o popup logo após ele aparecer e,
 * principalmente, evita empurrá-lo para outra tela quando o controle está em um
 * monitor secundário.</p>
 */
public final class PopupFixer {

    private static final String WATCHED = "gitpilot.popupFixer.watched";
    private static final String FALLBACK_OWNER = "gitpilot.popupFixer.fallbackOwner";
    private static final String PENDING_PLACEMENT = "gitpilot.popupFixer.pendingPlacement";
    private static final long CLICK_VALIDADE_NS = 2_000_000_000L;
    /** Distancia minima mantida entre o popup e as bordas da tela. */
    private static final double MARGIN = 4;
    /** Tolerancia para considerar que um clique pertence ao controle dono do menu. */
    private static final double CLICK_TOLERANCE = 48;

    private static double lastClickX = Double.NaN;
    private static double lastClickY = Double.NaN;
    private static long lastClickTime;

    private PopupFixer() {
    }

    /** Registra a posição do mouse para ancorar menus de contexto no clique. */
    public static void watchScene(Scene scene) {
        if (scene == null || scene.getProperties().containsKey(WATCHED)) {
            return;
        }
        scene.getProperties().put(WATCHED, Boolean.TRUE);
        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            lastClickX = event.getScreenX();
            lastClickY = event.getScreenY();
            lastClickTime = System.nanoTime();
        });
    }

    /** Observa um tooltip ou menu de contexto já criado. */
    public static void watch(PopupControl popup) {
        watch(popup, popup == null ? null : popup.getOwnerNode());
    }

    /**
     * Observa um popup informando também o controle dono. O popup de ComboBox
     * não informa {@code ownerNode}, por isso o próprio combo é usado como fallback.
     */
    public static void watch(final PopupControl popup, final Node ownerFallback) {
        if (popup == null) {
            return;
        }
        if (ownerFallback != null) {
            popup.getProperties().put(FALLBACK_OWNER, ownerFallback);
        }
        if (popup.getProperties().containsKey(WATCHED)) {
            return;
        }
        popup.getProperties().put(WATCHED, Boolean.TRUE);
        popup.showingProperty().addListener((obs, wasShowing, showing) -> {
            if (showing) {
                schedulePlace(popup);
                // O skin do ComboBox costuma ajustar o tamanho e a posição depois do
                // show(). Reaplica uma vez após o layout para não ficar na posição antiga.
                Platform.runLater(() -> schedulePlace(popup));
            }
        });
        // Quando o popup ganha o tamanho definitivo, a posição pode precisar de ajuste.
        popup.widthProperty().addListener((o, old, value) -> schedulePlace(popup));
        popup.heightProperty().addListener((o, old, value) -> schedulePlace(popup));
    }

    /**
     * Observa a lista suspensa de um ComboBox. O popup é criado pelo skin na
     * primeira abertura, por isso a consulta é feita quando o combo começa a
     * aparecer.
     */
    public static void watchComboBox(ComboBoxBase<?> combo) {
        if (combo == null || combo.getProperties().containsKey(WATCHED)) {
            return;
        }
        combo.getProperties().put(WATCHED, Boolean.TRUE);
        combo.showingProperty().addListener((obs, wasShowing, showing) -> {
            if (!showing) {
                return;
            }
            // O popup é criado pelo skin durante show(); esperar o fim do evento
            // evita reentrar na criação do skin enquanto ele está em andamento.
            Platform.runLater(() -> {
                PopupControl popup = popupOf(combo);
                if (popup != null) {
                    popup.getProperties().put(FALLBACK_OWNER, combo);
                    watch(popup, combo);
                    schedulePlace(popup);
                }
            });
        });
    }

    private static PopupControl popupOf(ComboBoxBase<?> combo) {
        Object skin = combo.getSkin();
        if (skin == null) {
            return null;
        }
        Class<?> type = skin.getClass();
        while (type != null && type != Object.class) {
            try {
                Field field = type.getDeclaredField("popup");
                field.setAccessible(true);
                Object value = field.get(skin);
                if (value instanceof PopupControl) {
                    return (PopupControl) value;
                }
            } catch (NoSuchFieldException e) {
                type = type.getSuperclass();
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    private static Node ownerFallbackOf(PopupControl popup) {
        Object stored = popup.getProperties().get(FALLBACK_OWNER);
        if (stored instanceof Node) {
            return (Node) stored;
        }
        return popup.getOwnerNode();
    }

    /**
     * Agenda um reposicionamento, agrupando vários pedidos do mesmo popup em um só.
     * Isso evita uma fila de {@code runLater} enquanto o popup está sendo redimensionado.
     */
    private static void schedulePlace(final PopupWindow popup) {
        if (!popup.isShowing() || popup.getProperties().put(PENDING_PLACEMENT, Boolean.TRUE) != null) {
            return;
        }
        final Node fallback = popup instanceof PopupControl
                ? ownerFallbackOf((PopupControl) popup) : popup.getOwnerNode();
        Platform.runLater(() -> {
            popup.getProperties().remove(PENDING_PLACEMENT);
            place(popup, fallback);
        });
    }

    private static void place(PopupWindow popup, Node ownerFallback) {
        if (!popup.isShowing()) {
            return;
        }
        // Popups de ComboBox não informam ownerNode; usamos o próprio combo.
        Node owner = popup.getOwnerNode() == null ? ownerFallback : popup.getOwnerNode();
        if (owner == null || owner.getScene() == null || !owner.isVisible()) {
            return;
        }

        Bounds bounds = screenBoundsOf(owner);
        if (!isFinite(bounds)) {
            return;
        }

        Rectangle2D screen = screenFor(bounds, owner);
        boolean onScreen = screen != null && overlaps(bounds, screen);

        double width = popup.getWidth();
        double height = popup.getHeight();
        double currentX = popup.getX();
        double currentY = popup.getY();

        // Se o JavaFX já colocou o popup encostado no controle e dentro da tela certa,
        // não mexe. Reposicionar à força é o que causa o efeito "descolado" quando há
        // diferença de escala/DPI entre os monitores.
        if (onScreen && width > 0 && height > 0
                && isAttachedToOwner(currentX, currentY, width, height, bounds)
                && isInside(currentX, currentY, width, height, screen)) {
            return;
        }

        boolean tooltip = popup instanceof Tooltip;
        boolean combo = owner instanceof ComboBoxBase;
        boolean contextMenu = popup instanceof ContextMenu;

        double x;
        double y;
        if (contextMenu && !combo && recentClickOn(bounds)) {
            x = lastClickX;
            y = lastClickY;
        } else if (tooltip) {
            x = bounds.getMaxX() + 6;
            y = bounds.getMaxY() + 4;
        } else if (combo) {
            // O skin do ComboBox centraliza a lista sobre o controle (a lista costuma
            // ser alguns pixels mais larga por causa da sombra). Reproduzir isso evita
            // um deslocamento horizontal ao reancorar o popup.
            x = bounds.getMinX() - (width - bounds.getWidth()) / 2;
            y = bounds.getMaxY() + 2;
        } else {
            x = bounds.getMinX();
            y = bounds.getMaxY() + 2;
        }

        // Só prende o popup à tela quando o controle realmente está nela. Se as
        // coordenadas vieram de outro espaço (DPI diferente), prender aqui seria
        // justamente o que joga o popup para outra tela ou para a borda errada.
        if (onScreen && width > 0 && height > 0) {
            if (tooltip && x + width > screen.getMaxX() - MARGIN) {
                x = bounds.getMinX() - width - 6;
            }
            if (y + height > screen.getMaxY() - MARGIN) {
                double above = bounds.getMinY() - height - 2;
                y = above >= screen.getMinY() + MARGIN ? above
                        : screen.getMaxY() - height - MARGIN;
            }
            x = clamp(x, screen.getMinX() + MARGIN, screen.getMaxX() - width - MARGIN);
            y = clamp(y, screen.getMinY() + MARGIN, screen.getMaxY() - height - MARGIN);
        }

        // PopupWindow posiciona a janela pelo âncora, não por x/y.
        popup.setAnchorLocation(PopupWindow.AnchorLocation.WINDOW_TOP_LEFT);
        popup.setAnchorX(x);
        popup.setAnchorY(y);
    }

    /**
     * Coordenadas de tela do controle. {@code localToScreen} é o caminho normal, mas
     * em monitores com escala diferente ele pode devolver coordenadas fora de todas
     * as telas. Nesse caso a posição é reconstruída a partir da janela, que continua
     * no espaço de coordenadas usado por {@link Screen}.
     */
    private static Bounds screenBoundsOf(Node owner) {
        Bounds direct = null;
        try {
            direct = owner.localToScreen(owner.getLayoutBounds());
        } catch (RuntimeException e) {
            // segue para a reconstrução
        }

        Scene scene = owner.getScene();
        Window window = scene == null ? null : scene.getWindow();
        Bounds rebuilt = rebuildScreenBounds(owner, scene, window);
        Rectangle2D windowScreen = screenForWindow(window);

        if (isFinite(direct)) {
            Rectangle2D directScreen = screenFor(direct, owner);
            boolean sameAsWindow = windowScreen == null || sameScreen(directScreen, windowScreen);
            if (sameAsWindow && overlapsAnyScreen(direct)) {
                return direct;
            }
        }
        if (isFinite(rebuilt)) {
            return rebuilt;
        }
        return direct;
    }

    /** Reconstrói as coordenadas de tela usando a posição da janela e o layout da cena. */
    private static Bounds rebuildScreenBounds(Node owner, Scene scene, Window window) {
        if (scene == null || window == null || !window.isShowing()) {
            return null;
        }
        try {
            Bounds inScene = owner.localToScene(owner.getLayoutBounds());
            if (!isFinite(inScene)) {
                return null;
            }
            double x = window.getX() + scene.getX() + inScene.getMinX();
            double y = window.getY() + scene.getY() + inScene.getMinY();
            return new BoundingBox(x, y, inScene.getWidth(), inScene.getHeight());
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Indica se o último clique foi recente e caiu sobre (ou perto de) o controle dono. */
    private static boolean recentClickOn(Bounds bounds) {
        if (!Double.isFinite(lastClickX) || !Double.isFinite(lastClickY)) {
            return false;
        }
        if (System.nanoTime() - lastClickTime >= CLICK_VALIDADE_NS) {
            return false;
        }
        return lastClickX >= bounds.getMinX() - CLICK_TOLERANCE
                && lastClickX <= bounds.getMaxX() + CLICK_TOLERANCE
                && lastClickY >= bounds.getMinY() - CLICK_TOLERANCE
                && lastClickY <= bounds.getMaxY() + CLICK_TOLERANCE;
    }

    private static boolean isFinite(Bounds bounds) {
        return bounds != null
                && Double.isFinite(bounds.getMinX()) && Double.isFinite(bounds.getMinY())
                && Double.isFinite(bounds.getWidth()) && Double.isFinite(bounds.getHeight());
    }

    private static double clamp(double value, double min, double max) {
        if (max < min) {
            return min;
        }
        return Math.max(min, Math.min(value, max));
    }

    /** O popup está logo acima/abaixo ou ao lado do controle, sem grande deslocamento. */
    private static boolean isAttachedToOwner(double x, double y, double width, double height,
            Bounds owner) {
        double tolerance = 64;
        boolean horizontal = x + width >= owner.getMinX() - tolerance
                && x <= owner.getMaxX() + tolerance;
        boolean vertical = y + height >= owner.getMinY() - tolerance
                && y <= owner.getMaxY() + tolerance;
        return horizontal && vertical;
    }

    private static boolean isInside(double x, double y, double width, double height,
            Rectangle2D screen) {
        double tolerance = 1;
        return x >= screen.getMinX() - tolerance
                && y >= screen.getMinY() - tolerance
                && x + width <= screen.getMaxX() + tolerance
                && y + height <= screen.getMaxY() + tolerance;
    }

    private static boolean overlaps(Bounds bounds, Rectangle2D rect) {
        double overlapX = Math.min(rect.getMaxX(), bounds.getMaxX())
                - Math.max(rect.getMinX(), bounds.getMinX());
        double overlapY = Math.min(rect.getMaxY(), bounds.getMaxY())
                - Math.max(rect.getMinY(), bounds.getMinY());
        return overlapX > 0 && overlapY > 0;
    }

    private static boolean overlapsAnyScreen(Bounds bounds) {
        try {
            for (Screen screen : Screen.getScreens()) {
                if (overlaps(bounds, screen.getVisualBounds())) {
                    return true;
                }
            }
        } catch (RuntimeException e) {
            return false;
        }
        return false;
    }

    private static boolean sameScreen(Rectangle2D a, Rectangle2D b) {
        if (a == null || b == null) {
            return false;
        }
        double tolerance = 0.5;
        return Math.abs(a.getMinX() - b.getMinX()) <= tolerance
                && Math.abs(a.getMinY() - b.getMinY()) <= tolerance
                && Math.abs(a.getMaxX() - b.getMaxX()) <= tolerance
                && Math.abs(a.getMaxY() - b.getMaxY()) <= tolerance;
    }

    /**
     * Escolhe a tela que mais se sobrepõe ao controle dono.
     *
     * <p>Usa {@link Screen#getScreens()} em vez de
     * {@code Screen.getScreensForRectangle}: esta última retorna resultados vazios
     * ou incorretos no JavaFX 8 quando os monitores têm escalas de DPI diferentes.
     * Quando nenhuma tela se sobrepõe (coordenadas vindas de outro espaço), escolhe
     * a tela mais próxima, nunca a primária por padrão.</p>
     */
    private static Rectangle2D screenFor(Bounds bounds, Node owner) {
        Rectangle2D best = null;
        double bestArea = 0;
        try {
            for (Screen screen : Screen.getScreens()) {
                Rectangle2D visual = screen.getVisualBounds();
                double overlapX = Math.max(0, Math.min(visual.getMaxX(), bounds.getMaxX())
                        - Math.max(visual.getMinX(), bounds.getMinX()));
                double overlapY = Math.max(0, Math.min(visual.getMaxY(), bounds.getMaxY())
                        - Math.max(visual.getMinY(), bounds.getMinY()));
                double area = overlapX * overlapY;
                if (area > bestArea) {
                    bestArea = area;
                    best = visual;
                }
            }
            if (best != null) {
                return best;
            }

            // Sem sobreposição: usa a tela mais próxima do centro do controle.
            double centerX = bounds.getMinX() + bounds.getWidth() / 2;
            double centerY = bounds.getMinY() + bounds.getHeight() / 2;
            best = nearestScreen(centerX, centerY);
            if (best != null) {
                return best;
            }
        } catch (RuntimeException e) {
            // Ambiente sem tela (testes headless): mantém as coordenadas calculadas.
        }

        Rectangle2D windowScreen = screenForWindow(owner == null || owner.getScene() == null
                ? null : owner.getScene().getWindow());
        if (windowScreen != null) {
            return windowScreen;
        }
        Screen primary = Screen.getPrimary();
        return primary == null ? null : primary.getVisualBounds();
    }

    /** Tela que contém o centro da janela, ou a mais próxima dele. */
    private static Rectangle2D screenForWindow(Window window) {
        if (window == null || !window.isShowing()) {
            return null;
        }
        try {
            double centerX = window.getX() + window.getWidth() / 2;
            double centerY = window.getY() + window.getHeight() / 2;
            Rectangle2D found = screenContaining(centerX, centerY);
            return found != null ? found : nearestScreen(centerX, centerY);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Rectangle2D screenContaining(double x, double y) {
        try {
            for (Screen screen : Screen.getScreens()) {
                Rectangle2D visual = screen.getVisualBounds();
                if (visual.contains(x, y)) {
                    return visual;
                }
            }
        } catch (RuntimeException e) {
            // sem telas disponíveis
        }
        return null;
    }

    /** Tela com menor distância até o ponto informado. */
    private static Rectangle2D nearestScreen(double x, double y) {
        Rectangle2D best = null;
        double bestDistance = Double.MAX_VALUE;
        try {
            for (Screen screen : Screen.getScreens()) {
                Rectangle2D visual = screen.getVisualBounds();
                double dx = Math.max(visual.getMinX() - x, Math.max(0, x - visual.getMaxX()));
                double dy = Math.max(visual.getMinY() - y, Math.max(0, y - visual.getMaxY()));
                double distance = dx * dx + dy * dy;
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = visual;
                }
            }
        } catch (RuntimeException e) {
            return null;
        }
        return best;
    }
}
