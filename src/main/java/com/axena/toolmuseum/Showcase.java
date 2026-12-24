package com.axena.toolmuseum;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;
import java.util.function.Function;

/** One tool as a 3D object that fits in one block, and the text about it. */
final class Showcase {

    /** How long a quarter turn takes. */
    static final int TURN_TICKS = 42;
    private static final float SIZE = 0.9f;
    /** Tools are flat, so this makes them thicker. */
    private static final float DEPTH = 1.8f;
    private static final float TEXT_SIZE = 0.4f;
    private static final double LINE_HEIGHT = 0.25 * TEXT_SIZE;
    private static final int BAR_LENGTH = 40;
    private static final int BLOCKS_IN_TEXT = 3;

    private final ItemFrame frame;
    private final ItemStack tool;
    private final ItemDisplay model;
    private final TextDisplay text;
    private final Interaction button;
    private int turns;
    private boolean written;

    Showcase(ItemFrame frame, ItemStack tool) {
        this.frame = frame;
        this.tool = tool;
        Location center = frame.getLocation().getBlock().getLocation().toCenterLocation();
        BlockFace facing = frame.getFacing();
        boolean onWall = facing.getModY() == 0;
        if (onWall) center.setDirection(facing.getDirection());

        model = center.getWorld().spawn(center, ItemDisplay.class, display -> {
            display.setPersistent(false);
            display.setItemStack(tool);
            display.setTransformation(pose());
        });
        text = center.getWorld().spawn(center, TextDisplay.class, display -> {
            display.setPersistent(false);
            // Only for players who look at the tool.
            display.setVisibleByDefault(false);
            display.setBillboard(onWall ? Display.Billboard.FIXED : Display.Billboard.VERTICAL);
            display.setBackgroundColor(Color.fromARGB(170, 20, 16, 30));
            display.setBrightness(new Display.Brightness(15, 15));
            display.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(TEXT_SIZE), new Quaternionf()));
        });
        button = center.getWorld().spawn(center.clone().subtract(0, SIZE / 2, 0), Interaction.class, area -> {
            area.setPersistent(false);
            area.setInteractionWidth(SIZE);
            area.setInteractionHeight(SIZE);
            area.setResponsive(true);
        });
    }

    ItemFrame frame() {
        return frame;
    }

    ItemStack tool() {
        return tool;
    }

    TextDisplay text() {
        return text;
    }

    Interaction button() {
        return button;
    }

    boolean isWhole() {
        return model.isValid() && text.isValid() && button.isValid();
    }

    void remove() {
        for (Entity part : new Entity[]{model, text, button}) part.remove();
    }

    private Transformation pose() {
        return new Transformation(new Vector3f(), new Quaternionf().rotateY((float) (Math.PI / 2 * turns)),
                new Vector3f(SIZE, SIZE, DEPTH), new Quaternionf());
    }

    /** The game of each player draws the movement in between. */
    void turn() {
        turns = (turns + 1) % 4;
        model.setInterpolationDelay(0);
        model.setInterpolationDuration(TURN_TICKS);
        model.setTransformation(pose());
    }

    /** Fills in the text when somebody looks at the tool for the first time. */
    void write(Function<ItemStack, Exhibit> look) {
        if (written) return;
        written = true;
        Exhibit exhibit = look.apply(tool);
        text.text(describe(exhibit));
        int blockLines = Tools.isTool(tool) ? 1 + Math.min(BLOCKS_IN_TEXT, exhibit.blocks().size()) : 0;
        text.teleport(textLocation(3 + blockLines));
    }

    /** Below the tool, or above it if there is no room below. */
    private Location textLocation(int lines) {
        Block block = frame.getLocation().getBlock();
        BlockFace facing = frame.getFacing();
        Location location = model.getLocation();
        // Flat against the wall, like a sign.
        location.subtract(facing.getModX() * 0.45, 0, facing.getModZ() * 0.45);
        double below = block.getY() - lines * LINE_HEIGHT - 0.03;
        double above = block.getY() + 1.03;
        boolean roomBelow = block.getRelative(BlockFace.DOWN).isPassable();
        boolean roomAbove = block.getRelative(BlockFace.UP).isPassable();
        if (roomBelow || roomAbove) {
            location.setY(roomBelow ? below : above);
        } else {
            // In front of the tool, because there is no room anywhere else.
            location.add(facing.getModX() * 0.94, 0, facing.getModZ() * 0.94);
            location.setY(block.getY() + 0.03);
        }
        return location;
    }

    static Component describe(Exhibit exhibit) {
        ItemStack tool = exhibit.tool();
        int max = Tools.maxDurability(tool);
        int left = Tools.durability(tool);
        TextColor color = Exhibit.color(tool);
        TextComponent.Builder text = Component.text().append(Tools.name(tool).colorIfAbsent(NamedTextColor.GOLD)).appendNewline();
        if (tool.getItemMeta().isUnbreakable()) {
            text.append(Component.text("Unbreakable", color));
        } else {
            int filled = filled(left, max);
            text.append(Component.text("|".repeat(filled), color)).append(Component.text("|".repeat(BAR_LENGTH - filled), NamedTextColor.DARK_GRAY)).appendNewline();
            text.append(Component.text(Tools.isBroken(tool) ? "Broken" : Tools.number(left) + " / " + Tools.number(max), color));
        }
        if (!Tools.isTool(tool)) return text.build();
        text.appendNewline().append(Component.text(Tools.number(exhibit.total()) + " blocks broken", NamedTextColor.WHITE));
        exhibit.blocks().entrySet().stream().limit(BLOCKS_IN_TEXT).forEach((Map.Entry<String, Long> block) -> text.appendNewline()
                .append(Component.text(Tools.number(block.getValue()) + " ", NamedTextColor.GRAY))
                .append(Exhibit.blockName(block.getKey()).color(NamedTextColor.GRAY)));
        return text.build();
    }

    /** How much of the bar has a color. It is only empty at the last point. */
    static int filled(int left, int max) {
        return left <= 1 ? 0 : Math.clamp((long) left * BAR_LENGTH / max, 1, BAR_LENGTH);
    }
}
