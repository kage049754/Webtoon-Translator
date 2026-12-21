package com.claude.webtoontranslator.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrImageTilingPolicyTest {
    @Test fun smallImageUsesOneFullPageTile() {
        assertEquals(
            listOf(OcrImageTileBounds(0, 0, 1080, 2400)),
            OcrImageTilingPolicy.tiles(1080, 2400)
        )
    }

    @Test fun tallWebtoonUsesOverlappingVerticalTiles() {
        val tiles = OcrImageTilingPolicy.tiles(1080, 5000)
        assertEquals(3, tiles.size)
        assertEquals(OcrImageTileBounds(0, 0, 1080, 2560), tiles[0])
        assertEquals(OcrImageTileBounds(0, 2304, 1080, 4864), tiles[1])
        assertEquals(OcrImageTileBounds(0, 4608, 1080, 5000), tiles[2])
        assertTrue(tiles.zipWithNext().all { (first, second) -> first.bottom > second.top })
    }

    @Test fun wideImageUsesOverlappingHorizontalTiles() {
        val tiles = OcrImageTilingPolicy.tiles(5000, 1080)
        assertEquals(3, tiles.size)
        assertEquals(OcrImageTileBounds(0, 0, 2560, 1080), tiles[0])
        assertEquals(OcrImageTileBounds(2304, 0, 4864, 1080), tiles[1])
        assertEquals(OcrImageTileBounds(4608, 0, 5000, 1080), tiles[2])
    }

    @Test fun largePageUsesGridAndEveryTileStaysWithinBounds() {
        val tiles = OcrImageTilingPolicy.tiles(5000, 5000)
        assertEquals(9, tiles.size)
        assertTrue(tiles.all { tile ->
            tile.left >= 0 && tile.top >= 0 && tile.right <= 5000 && tile.bottom <= 5000 &&
                tile.width in 1..OcrImageTilingPolicy.MAX_TILE_EDGE &&
                tile.height in 1..OcrImageTilingPolicy.MAX_TILE_EDGE
        })
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidImageSize() {
        OcrImageTilingPolicy.tiles(0, 100)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOverlapThatWouldNotProgress() {
        OcrImageTilingPolicy.tiles(3000, 1000, maxEdge = 1000, overlap = 1000)
    }
}
