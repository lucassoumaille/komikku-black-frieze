package noir

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NoircisseurTest {
    private val w = 400
    private val h = 600
    private val blanc = 0xFFFFFFFF.toInt()
    private val noir = 0xFF000000.toInt()
    private val bleu = 0xFF3C5A78.toInt()

    private fun page() = IntArray(w * h) { blanc }

    private fun IntArray.rect(x0: Int, y0: Int, x1: Int, y1: Int, c: Int) = apply {
        for (y in y0 until y1) for (x in x0 until x1) this[y * w + x] = c
    }

    private fun IntArray.at(x: Int, y: Int) = this[y * w + x]

    @Test
    fun `la gouttiere devient noire, la case et la bulle fermee restent`() {
        val p = page()
            .rect(50, 100, 350, 300, noir).rect(54, 104, 200, 296, blanc).rect(200, 104, 346, 296, bleu)
            .rect(100, 400, 300, 500, noir).rect(102, 402, 298, 498, blanc)
        Noircisseur(p, w, h).appliquer() shouldBe true
        p.at(10, 10) shouldBe noir
        p.at(200, 350) shouldBe noir
        p.at(120, 200) shouldBe blanc
        p.at(300, 200) shouldBe bleu
        p.at(200, 450) shouldBe blanc
    }

    @Test
    fun `un texte sans bulle devient clair`() {
        val p = page().rect(100, 100, 104, 115, noir)
        Noircisseur(p, w, h).appliquer() shouldBe true
        p.at(102, 107) shouldBe blanc
    }

    @Test
    fun `une page sans gouttiere est laissee intacte`() {
        val p = page().rect(0, 0, w, h, bleu).rect(100, 100, 300, 300, blanc)
        val avant = p.copyOf()
        Noircisseur(p, w, h).appliquer() shouldBe false
        p.contentEquals(avant) shouldBe true
    }

    @Test
    fun `une marge laterale sans ligne blanche complete est noircie`() {
        val p = page().rect(0, 0, 300, h, bleu)
        Noircisseur(p, w, h).appliquer() shouldBe true
        p.at(380, 300) shouldBe noir
        p.at(100, 300) shouldBe bleu
    }
}
