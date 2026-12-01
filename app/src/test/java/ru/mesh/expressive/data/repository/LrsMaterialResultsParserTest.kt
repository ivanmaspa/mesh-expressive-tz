package ru.mesh.expressive.data.repository

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LrsMaterialResultsParserTest {

    @Test
    fun `parseLrsResultsMap picks best attempt and maps status`() {
        val json = """
            {
              "content": [
                {
                  "context": { "material_id": "mat-1" },
                  "status": 2,
                  "recommended_mark": 2,
                  "recommended_mark_scale": 4
                },
                {
                  "context": { "material_id": "mat-1" },
                  "status": 2,
                  "recommended_mark": 4,
                  "recommended_mark_scale": 4
                },
                {
                  "context": { "material_id": "mat-2" },
                  "status": 1,
                  "recommended_mark": null,
                  "recommended_mark_scale": null
                }
              ],
              "last": true
            }
        """.trimIndent()

        val parsed = parseLrsResultsMap(JsonParser.parseString(json))
        assertEquals(2, parsed.size)

        val mat1 = parsed["mat-1"]!!
        assertTrue(mat1.isDone)
        assertFalse(mat1.needsReview)
        assertEquals("4/4", mat1.scoreText)

        val mat2 = parsed["mat-2"]!!
        assertFalse(mat2.isDone)
        assertTrue(mat2.needsReview)
        assertEquals(null, mat2.scoreText)
    }
}
