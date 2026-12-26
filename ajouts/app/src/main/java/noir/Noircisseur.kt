package noir

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Noircit les gouttières blanches d'une page de webtoon sans toucher aux cases ni aux bulles.
 * Kotlin pur (aucune dépendance Android) : testable sur un simple PC.
 */
class Noircisseur(private val px: IntArray, private val w: Int, private val h: Int) {

    private val state = ByteArray(px.size)

    /** Modifie [px] (ARGB) sur place. Renvoie false si la page n'a pas de gouttière blanche. */
    fun appliquer(): Boolean {
        require(px.size == w * h)
        if (w < 32 || h < 32) return false
        if (!trouverGouttieres()) return false
        classerIlots()
        contourClair()
        peindre()
        return true
    }

    // --- 1. Gouttières -------------------------------------------------------------------------

    private fun trouverGouttieres(): Boolean {
        // L'érosion bouche les petites fuites dans les traits fins
        val r = max(1, (RAYON * w / 1000f).roundToInt())
        for (i in px.indices) if (minC(px[i]) >= BLANC) state[i] = COEUR
        eroder(r)

        val pile = Pile()
        var trouve = false
        // Graine sûre : une ligne blanche sur toute la largeur
        for (y in 0 until h) {
            val o = y * w
            var x = 0
            while (x < w && (state[o + x] == COEUR || state[o + x] == GOUTTIERE)) x++
            if (x == w && state[o] == COEUR) {
                remplir(o, GOUTTIERE, pile)
                trouve = true
            }
        }
        // Graine latérale : bande collée à un bord, d'un blanc pur et à peu près rectangulaire
        for (y in 0 until h) {
            for (i in intArrayOf(y * w, y * w + w - 1)) {
                if (state[i] != COEUR) continue
                val z = remplir(i, REFUSE, pile)
                val zw = z.x1 - z.x0 + 1
                val zh = z.y1 - z.y0 + 1
                if (zh > 0.08f * w && z.aire > 0.8f * zw * zh && z.purs > 0.97f * z.aire) {
                    for (yy in z.y0..z.y1) for (xx in z.x0..z.x1) {
                        val j = yy * w + xx
                        // Les zones refusées plus tôt restent refusées : seule celle-ci touche cette boîte à >80 %
                        if (state[j] == REFUSE) state[j] = GOUTTIERE
                    }
                    trouve = true
                }
            }
        }
        for (i in state.indices) if (state[i] != GOUTTIERE) state[i] = FOND
        if (!trouve) return false

        etendre(r + 1, BLANC) // rend ce que l'érosion avait pris
        etendre(3, PRESQUE_BLANC) // bruit de compression le long des cases
        return true
    }

    /** Érosion carrée séparable ; l'extérieur de l'image compte comme blanc. */
    private fun eroder(r: Int) {
        val ligne = ByteArray(max(w, h))
        fun passe(debut: Int, pas: Int, n: Int) {
            for (k in 0 until n) ligne[k] = state[debut + k * pas]
            var dernier = -r - 1
            for (k in 0 until n + r) {
                if (k < n && ligne[k] != COEUR) dernier = k
                val c = k - r
                if (c >= 0 && dernier >= c - r) state[debut + c * pas] = FOND
            }
        }
        for (y in 0 until h) passe(y * w, 1, w)
        for (x in 0 until w) passe(x, w, h)
    }

    /** Étend la gouttière de [pas] pixels, uniquement à travers des pixels de clarté >= [seuil]. */
    private fun etendre(pas: Int, seuil: Int) {
        var front = Pile()
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (state[i] == GOUTTIERE && voisinFond(i, x, y)) front.push(i)
        }
        repeat(pas) {
            val suite = Pile()
            while (front.n > 0) {
                val i = front.pop()
                val x = i % w
                val y = i / w
                for (yy in max(0, y - 1)..min(h - 1, y + 1)) for (xx in max(0, x - 1)..min(w - 1, x + 1)) {
                    val j = yy * w + xx
                    if (state[j] == FOND && minC(px[j]) >= seuil) {
                        state[j] = GOUTTIERE
                        suite.push(j)
                    }
                }
            }
            front = suite
        }
    }

    private fun voisinFond(i: Int, x: Int, y: Int): Boolean {
        for (yy in max(0, y - 1)..min(h - 1, y + 1)) for (xx in max(0, x - 1)..min(w - 1, x + 1)) {
            if (state[yy * w + xx] == FOND) return true
        }
        return false
    }

    private class Zone(var x0: Int, var y0: Int, var x1: Int, var y1: Int, var aire: Int = 0, var purs: Int = 0)

    private fun remplir(depart: Int, marque: Byte, pile: Pile): Zone {
        val z = Zone(depart % w, depart / w, depart % w, depart / w)
        state[depart] = marque
        pile.push(depart)
        while (pile.n > 0) {
            val i = pile.pop()
            val x = i % w
            val y = i / w
            z.x0 = min(z.x0, x)
            z.x1 = max(z.x1, x)
            z.y0 = min(z.y0, y)
            z.y1 = max(z.y1, y)
            z.aire++
            if (minC(px[i]) >= 254) z.purs++
            if (x > 0 && state[i - 1] == COEUR) { state[i - 1] = marque; pile.push(i - 1) }
            if (x < w - 1 && state[i + 1] == COEUR) { state[i + 1] = marque; pile.push(i + 1) }
            if (y > 0 && state[i - w] == COEUR) { state[i - w] = marque; pile.push(i - w) }
            if (y < h - 1 && state[i + w] == COEUR) { state[i + w] = marque; pile.push(i + w) }
        }
        return z
    }

    // --- 2. Îlots posés sur la gouttière : cases, bulles, texte, onomatopées --------------------

    /** Composantes connexes (8-voisinage) par segments horizontaux : bien moins de mémoire qu'une étiquette par pixel. */
    private fun classerIlots() {
        val segs = Pile() // triplets y, x0, x1
        val parent = Pile()
        fun racine(a: Int): Int {
            var r = a
            while (parent.d[r] != r) {
                parent.d[r] = parent.d[parent.d[r]]
                r = parent.d[r]
            }
            return r
        }
        var precDebut = 0
        var precFin = 0
        for (y in 0 until h) {
            val debut = parent.n
            var p = precDebut
            var x = 0
            while (x < w) {
                if (state[y * w + x] == GOUTTIERE) { x++; continue }
                val x0 = x
                while (x < w && state[y * w + x] != GOUTTIERE) x++
                val x1 = x - 1
                val id = parent.n
                parent.push(id)
                segs.push(y)
                segs.push(x0)
                segs.push(x1)
                while (p < precFin && segs.d[p * 3 + 2] < x0 - 1) p++
                var q = p
                while (q < precFin && segs.d[q * 3 + 1] <= x1 + 1) {
                    val a = racine(id)
                    val b = racine(q)
                    if (a != b) parent.d[max(a, b)] = min(a, b)
                    q++
                }
            }
            precDebut = debut
            precFin = parent.n
        }

        val n = parent.n
        val bx0 = IntArray(n) { Int.MAX_VALUE }
        val bx1 = IntArray(n)
        val by0 = IntArray(n) { Int.MAX_VALUE }
        val by1 = IntArray(n)
        val aire = IntArray(n)
        val encre = IntArray(n)
        val fonce = BooleanArray(n)
        for (s in 0 until n) {
            val c = racine(s)
            val y = segs.d[s * 3]
            val x0 = segs.d[s * 3 + 1]
            val x1 = segs.d[s * 3 + 2]
            bx0[c] = min(bx0[c], x0)
            bx1[c] = max(bx1[c], x1)
            by0[c] = min(by0[c], y)
            by1[c] = max(by1[c], y)
            aire[c] += x1 - x0 + 1
            for (i in y * w + x0..y * w + x1) {
                if (maxC(px[i]) < 70) encre[c]++
                if (minC(px[i]) < 200) fonce[c] = true
            }
        }
        for (s in 0 until n) {
            val c = racine(s)
            val cw = bx1[c] - bx0[c] + 1
            val ch = by1[c] - by0[c] + 1
            val auBord = bx0[c] == 0 || by0[c] == 0 || bx1[c] == w - 1 || by1[c] == h - 1
            val marque = when {
                // poussière claire
                !fonce[c] && aire[c] < 0.0004f * w * w -> GOUTTIERE
                // petit : texte sans bulle, à éclaircir
                ch < PETIT * w && !auBord -> TEXTE
                // gros, noir, non rectangulaire : onomatopée ou bulle ouverte, à souligner d'un contour clair
                encre[c] > 0.6f * aire[c] && aire[c] < 0.85f * cw * ch -> ENCRE
                else -> continue
            }
            state.fill(marque, segs.d[s * 3] * w + segs.d[s * 3 + 1], segs.d[s * 3] * w + segs.d[s * 3 + 2] + 1)
        }
    }

    private fun contourClair() {
        val r = max(1, (w / 400f).roundToInt())
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            if (state[i] != ENCRE) continue
            // seuls les pixels au bord de l'îlot ont une gouttière voisine
            for (yy in max(0, y - r)..min(h - 1, y + r)) for (xx in max(0, x - r)..min(w - 1, x + r)) {
                val dx = xx - x
                val dy = yy - y
                if (dx * dx + dy * dy <= r * r && state[yy * w + xx] == GOUTTIERE) state[yy * w + xx] = CONTOUR
            }
        }
    }

    // --- 3. Peinture ---------------------------------------------------------------------------

    private fun peindre() {
        // Le liseré lit ses voisins d'origine : on garde les lignes déjà repeintes à part
        val tampon = Array(3) { IntArray(w) }
        for (y in 0 until h) {
            val sortie = tampon[y % 3]
            for (x in 0 until w) {
                val i = y * w + x
                val p = px[i]
                sortie[x] = when (state[i]) {
                    GOUTTIERE -> NOIR
                    CONTOUR -> GRIS_CLAIR
                    TEXTE -> inverserClarte(p)
                    else -> if (presGouttiere(x, y)) retirerBlanc(p, x, y) else p
                }
            }
            if (y >= 2) tampon[(y - 2) % 3].copyInto(px, (y - 2) * w)
        }
        for (y in max(0, h - 2) until h) tampon[y % 3].copyInto(px, y * w)
    }

    private fun presGouttiere(x: Int, y: Int): Boolean {
        for (yy in max(0, y - 2)..min(h - 1, y + 2)) for (xx in max(0, x - 2)..min(w - 1, x + 2)) {
            val s = state[yy * w + xx]
            if (s == GOUTTIERE || s == CONTOUR) return true
        }
        return false
    }

    /** Retire le blanc mélangé par l'anticrénelage, pour éviter un liseré clair autour des cases. */
    private fun retirerBlanc(p: Int, x: Int, y: Int): Int {
        var fr = 255
        var fg = 255
        var fb = 255
        for (yy in max(0, y - 2)..min(h - 1, y + 2)) for (xx in max(0, x - 2)..min(w - 1, x + 2)) {
            val q = px[yy * w + xx]
            fr = min(fr, r(q))
            fg = min(fg, g(q))
            fb = min(fb, b(q))
        }
        if (max(fr, max(fg, fb)) > 235) return p
        val a = maxOf(
            (255 - r(p)) / max(255f - fr, 1f),
            (255 - g(p)) / max(255f - fg, 1f),
            (255 - b(p)) / max(255f - fb, 1f),
        ).coerceIn(0f, 1f)
        val retrait = ((1 - a) * 255).roundToInt()
        return argb(r(p) - retrait, g(p) - retrait, b(p) - retrait)
    }

    /** Noir -> blanc en gardant la teinte (un « BOUM » rouge reste rouge). */
    private fun inverserClarte(p: Int): Int {
        val d = 255 - maxC(p) - minC(p)
        return argb(r(p) + d, g(p) + d, b(p) + d)
    }

    /** Pile d'entiers sans boxing. */
    private class Pile {
        var d = IntArray(1024)
        var n = 0
        fun push(v: Int) {
            if (n == d.size) d = d.copyOf(n * 2)
            d[n++] = v
        }
        fun pop() = d[--n]
    }

    private companion object {
        /** Clarté minimale d'un pixel de gouttière. */
        const val BLANC = 246
        const val PRESQUE_BLANC = 225

        /** Rayon d'érosion, en pixels pour 1000 px de large. */
        const val RAYON = 3f

        /** Hauteur maximale d'un texte sans bulle, en fraction de la largeur. */
        const val PETIT = 0.07f

        const val NOIR = 0xFF000000.toInt()
        const val GRIS_CLAIR = 0xFFD7D7D7.toInt()

        const val FOND: Byte = 0
        const val COEUR: Byte = 1
        const val GOUTTIERE: Byte = 2
        const val REFUSE: Byte = 3
        const val TEXTE: Byte = 4
        const val ENCRE: Byte = 5
        const val CONTOUR: Byte = 6

        fun r(p: Int) = p shr 16 and 255
        fun g(p: Int) = p shr 8 and 255
        fun b(p: Int) = p and 255
        fun minC(p: Int) = min(r(p), min(g(p), b(p)))
        fun maxC(p: Int) = max(r(p), max(g(p), b(p)))
        fun argb(r: Int, g: Int, b: Int) =
            NOIR or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)
    }
}
