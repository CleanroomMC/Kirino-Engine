package com.cleanroommc.kirino.ui.simpletext.backend;

import com.cleanroommc.kirino.ui.simpletext.ST_FontBackendType;
import com.cleanroommc.kirino.ui.simpletext.SimpleTextProducer;
import com.cleanroommc.kirino.ui.simpletext.SimpleTextRuntime;
import com.cleanroommc.kirino.ui.simpletext.command.TextCommandList;
import com.cleanroommc.kirino.ui.simpletext.glyph.GlyphMetrics;
import com.cleanroommc.kirino.ui.simpletext.text.CodepointIterator;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.freetype.FT_Face;
import org.lwjgl.util.freetype.FT_Vector;
import org.lwjgl.util.freetype.FreeType;

import java.awt.*;
import java.util.function.IntConsumer;

/**
 * The whole "canvas" uses the top-left pivot coordinate system,
 * so do the individual glyphs.
 *
 * @see <a href="https://freetype.org/freetype2/docs/glyphs/glyph-metrics-3.svg">Glyph metrics explanation</a>
 */
public class DefaultTextProducer implements SimpleTextProducer {

    /**
     * <p>Unit: logical GUI units</p>
     */
    private final static float STANDARD_FONT_SIZE = 8.6f;

    // FontRenderer's legacy atlas
    // all other codepoints use its half-pixel shadow
    private static final String VANILLA_LEGACY_GLYPHS = "\u00c0\u00c1\u00c2\u00c8\u00ca\u00cb\u00cd\u00d3\u00d4\u00d5\u00da\u00df\u00e3\u00f5\u011f\u0130\u0131\u0152\u0153\u015e\u015f\u0174\u0175\u017e\u0207\u0000\u0000\u0000\u0000\u0000\u0000\u0000 !\"#$%&'()*+,-./0123456789:;<=>?@ABCDEFGHIJKLMNOPQRSTUVWXYZ[\\]^_`abcdefghijklmnopqrstuvwxyz{|}~\u0000\u00c7\u00fc\u00e9\u00e2\u00e4\u00e0\u00e5\u00e7\u00ea\u00eb\u00e8\u00ef\u00ee\u00ec\u00c4\u00c5\u00c9\u00e6\u00c6\u00f4\u00f6\u00f2\u00fb\u00f9\u00ff\u00d6\u00dc\u00f8\u00a3\u00d8\u00d7\u0192\u00e1\u00ed\u00f3\u00fa\u00f1\u00d1\u00aa\u00ba\u00bf\u00ae\u00ac\u00bd\u00bc\u00a1\u00ab\u00bb\u2591\u2592\u2593\u2502\u2524\u2561\u2562\u2556\u2555\u2563\u2551\u2557\u255d\u255c\u255b\u2510\u2514\u2534\u252c\u251c\u2500\u253c\u255e\u255f\u255a\u2554\u2569\u2566\u2560\u2550\u256c\u2567\u2568\u2564\u2565\u2559\u2558\u2552\u2553\u256b\u256a\u2518\u250c\u2588\u2584\u258c\u2590\u2580\u03b1\u03b2\u0393\u03c0\u03a3\u03c3\u03bc\u03c4\u03a6\u0398\u03a9\u03b4\u221e\u2205\u2208\u2229\u2261\u00b1\u2265\u2264\u2320\u2321\u00f7\u2248\u00b0\u2219\u00b7\u221a\u207f\u00b2\u25a0\u0000";

    static float vanillaShadowOffset(int codepoint) {
        return VANILLA_LEGACY_GLYPHS.indexOf(codepoint) >= 0 ? 1.0f : 0.5f;
    }

    private final SimpleTextRuntime context;
    private final int pixelSize;

    /**
     * <p>Unit: logical GUI units</p>
     */
    private final float standardFontSize;
    private final TextCommandList cmdList = new TextCommandList(64);

    private boolean batching;

    /**
     * <p>Unit: logical GUI units</p>
     */
    private float penX;

    /**
     * <p>Unit: logical GUI units</p>
     */
    private float penY;

    /**
     * <p>Unit: logical GUI units</p>
     * <p>Note: Estimate under {@link #standardFontSize}.</p>
     */
    private float lineHeightEstimate;

    private void estimateLineHeight() {
        String testText = "QWERTYUIOPASDFGHJKLZXCVBNMqwertyuiopasdfghjklzxcvbnm";

        final float[] lineHeight = {-1f};

        (new CodepointIterator(testText)).forEachRemaining((IntConsumer) (codepoint) -> {
            int glyph = context.getFont().getGlyphIndex(codepoint);
            if (glyph == 0) {
                return;
            }

            GlyphMetrics metrics = context.getGlyphMetrics(glyph);
            lineHeight[0] = Math.max(lineHeight[0], pixel2screen(metrics.getBearingY(), standardFontSize));
        });

        lineHeightEstimate = lineHeight[0] * 1.05f;
    }

    public DefaultTextProducer(@NonNull SimpleTextRuntime context, int pixelSize) {
        this(context, pixelSize, STANDARD_FONT_SIZE);
    }

    public DefaultTextProducer(@NonNull SimpleTextRuntime context, int pixelSize, float standardFontSize) {
        Preconditions.checkNotNull(context);
        Preconditions.checkState(context.getFont().type() == ST_FontBackendType.FREE_TYPE,
                "Must have a FreeType backend context.");
        Preconditions.checkArgument(standardFontSize > 0,
                "Argument \"standardFontSize\"=%s must be positive.", standardFontSize);

        this.context = context;
        this.pixelSize = pixelSize;
        this.standardFontSize = standardFontSize;

        estimateLineHeight();
    }

    /**
     * @return The distance in logical GUI units converted from font raster pixels
     */
    private float pixel2screen(float pixel, float fontSize) {
        return (pixel / (float) pixelSize) * fontSize;
    }

    /**
     * It moves the pen position instead of returning something.
     */
    private void kerning(int leftGlyph, int rightGlyph, float fontSize) {
        if (leftGlyph == 0 || rightGlyph == 0) {
            return;
        }

        Preconditions.checkState(context.getFont().fontObj() instanceof FT_Face,
                "Font object isn't an instance of FT_Face, breaking the protocol!");

        FT_Face face = (FT_Face) context.getFont().fontObj();

        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer pointer = stack.mallocPointer(1);
            try (FT_Vector vector = new FT_Vector(pointer.getByteBuffer(1))) {
                int error = FreeType.FT_Get_Kerning(
                        face,
                        leftGlyph,
                        rightGlyph,
                        FreeType.FT_KERNING_DEFAULT,
                        vector);

                if (error != FreeType.FT_Err_Ok) {
                    return;
                }

                float advanceX = vector.x() / 64f;
                float advanceY = vector.y() / 64f;

                penX += pixel2screen(advanceX, fontSize);
                penY += pixel2screen(advanceY, fontSize);
            }
        }
    }

    /**
     * <p>Unit: logical GUI units</p>
     */
    private float calcMissingGlyphSize(float fontSize) {
        return fontSize;
    }

    @Override
    public float standardFontSize() {
        return standardFontSize;
    }

    /**
     * <p>Unit: logical GUI units</p>
     */
    public float calcLineHeight(@NonNull String text, float fontSize) {
        Preconditions.checkNotNull(text);

        final float[] lineHeight = {lineHeightEstimate};

        (new CodepointIterator(text)).forEachRemaining((IntConsumer) (codepoint) -> {
            int glyph = context.getFont().getGlyphIndex(codepoint);
            if (glyph == 0) {
                return;
            }

            GlyphMetrics metrics = context.getGlyphMetrics(glyph);
            lineHeight[0] = Math.max(lineHeight[0], pixel2screen(metrics.getBearingY(), standardFontSize));
        });

        return lineHeight[0] / standardFontSize * fontSize;
    }

    public void beginBatch() {
        Preconditions.checkState(!batching, "Must not be batching.");

        batching = true;

        cmdList.clear();

        penX = 0;
        penY = 0;
    }

    public void endBatch() {
        Preconditions.checkState(batching, "Must be batching already.");

        batching = false;
    }

    private void appendInternal(
            String text,
            float x,
            float y,
            float fontSize,
            float @Nullable [] size,
            int @Nullable [] color,
            int @Nullable [] hint,
            @Nullable LineInfo outLineInfo) {

        Preconditions.checkState((size == null && color == null && hint == null) ||
                (size != null && color != null && hint != null),
                "Arguments \"size\", \"color\", \"hint\" must be all null or all non-null.");

        boolean paramOverride = size != null;

        penX = x;
        penY = y;

        float initPenX = penX;
        float initPenY = penY;
        float maxBearingY = 0;
        float maxY = initPenY;
        float lineHeight = calcLineHeight(text, fontSize); // top to baseline
        float missingGlyphSize = calcMissingGlyphSize(fontSize);

        int prevGlyph = 0;
        int index = 0;
        CodepointIterator iterator = new CodepointIterator(text);

        int codepointCount = 0;
        float[] progressiveLength = null;
        if (outLineInfo != null) {
            codepointCount = CodepointIterator.count(text);
            progressiveLength = new float[codepointCount];
        }

        while (iterator.hasNext()) {
            int codepoint = iterator.nextInt();
            int glyph = context.getFont().getGlyphIndex(codepoint);

            float topY = penY;
            float baselineY = topY + lineHeight;

            if (glyph == 0) {
                cmdList.push(
                        0,
                        penX,
                        baselineY - missingGlyphSize,
                        missingGlyphSize,
                        missingGlyphSize,
                        paramOverride ? size[index] : 1f,
                        paramOverride ? color[index] : Color.WHITE.getRGB(),
                        paramOverride ? hint[index] : 0,
                        vanillaShadowOffset(codepoint));

                penX += missingGlyphSize;
            } else {
                if (context.getFont().hasKerning()) {
                    kerning(prevGlyph, glyph, fontSize);
                }

                GlyphMetrics metrics = context.getGlyphMetrics(glyph);

                // bottom-left corner
                float drawX =
                        penX
                        + pixel2screen(metrics.getBearingX() - metrics.getSdfPadding(), fontSize);
                float drawY =
                        baselineY
                        + pixel2screen(- metrics.getBearingY() - metrics.getSdfPadding(), fontSize);

                cmdList.push(
                        glyph,
                        drawX, drawY,
                        pixel2screen(metrics.getSdfWidth(), fontSize),
                        pixel2screen(metrics.getSdfHeight(), fontSize),
                        paramOverride ? size[index] : 1f,
                        paramOverride ? color[index] : Color.WHITE.getRGB(),
                        paramOverride ? hint[index] : 0,
                        vanillaShadowOffset(codepoint));

                penX += pixel2screen(metrics.getAdvanceX(), fontSize);

                maxY = Math.max(maxY, baselineY + pixel2screen(metrics.getGlyphHeight() - metrics.getBearingY(), fontSize));
                maxBearingY = Math.max(maxBearingY, pixel2screen(metrics.getBearingY(), fontSize));
            }

            if (outLineInfo != null) {
                progressiveLength[index] = penX - initPenX;
            }

            prevGlyph = glyph;
            index++;
        }

        if (outLineInfo != null) {
            outLineInfo.set(
                    penX - initPenX,
                    lineHeight,
                    initPenX,
                    penX,
                    initPenY + lineHeight - maxBearingY,
                    maxY,
                    codepointCount,
                    progressiveLength);
        }
    }

    public void append(
            @NonNull String text,
            float x,
            float y,
            float fontSize,
            @Nullable LineInfo outLineInfo) {

        Preconditions.checkState(batching, "Must be batching already.");
        Preconditions.checkNotNull(text);
        Preconditions.checkArgument(!text.isEmpty(),
                "Argument \"text\" must not be empty.");

        if (outLineInfo != null) {
            Preconditions.checkArgument(outLineInfo.isEmpty(),
                    "Argument \"outLineInfo\" must be empty if non-null.");
        }

        appendInternal(text, x, y, fontSize, null, null, null, outLineInfo);
    }

    public void append(
            @NonNull String text,
            float x,
            float y,
            float fontSize,
            float @NonNull [] size,
            int @NonNull [] color,
            int @NonNull [] hint,
            @Nullable LineInfo outLineInfo) {

        Preconditions.checkState(batching, "Must be batching already.");
        Preconditions.checkNotNull(text);
        Preconditions.checkArgument(!text.isEmpty(),
                "Argument \"text\" must not be empty.");
        Preconditions.checkNotNull(size);
        Preconditions.checkNotNull(color);
        Preconditions.checkNotNull(hint);

        int cpCount = CodepointIterator.count(text);
        Preconditions.checkArgument(size.length == cpCount,
                "Argument \"size\"'s lenght=%s must match the codepoint count=%s.",
                size.length, cpCount);
        Preconditions.checkArgument(color.length == cpCount,
                "Argument \"color\"'s lenght=%s must match the codepoint count=%s.",
                size.length, cpCount);
        Preconditions.checkArgument(hint.length == cpCount,
                "Argument \"hint\"'s lenght=%s must match the codepoint count=%s.",
                size.length, cpCount);

        if (outLineInfo != null) {
            Preconditions.checkArgument(outLineInfo.isEmpty(),
                    "Argument \"outLineInfo\" must be empty if non-null.");
        }

        appendInternal(text, x, y, fontSize, size, color, hint, outLineInfo);
    }

    @NonNull
    public TextCommandList submit() {
        Preconditions.checkState(!batching, "Must not be batching.");

        return cmdList;
    }

    @Override
    public void close() {
        // NO OP
    }
}
