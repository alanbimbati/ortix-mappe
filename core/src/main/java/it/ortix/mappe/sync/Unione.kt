package it.ortix.mappe.sync

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/**
 * L'unione vale in qualunque ordine e quante volte si vuole: due telefoni che vedono le stesse
 * modifiche arrivano allo stesso file, senza riscriverselo a vicenda.
 */
object Unione {
    private val ORDINE = compareByDescending<Variante> { it.quando }.thenBy { it.valore.toString() }.thenBy { it.da }

    /** Toglie i valori superati e fonde quelli uguali. */
    fun normale(varianti: List<Variante>): Campo {
        val vive = varianti.filter { v -> varianti.none { it.versione != v.versione && it.versione.copre(v.versione) } }
        val fuse = vive.groupBy { it.valore }.values.map { g ->
            g.sortedWith(ORDINE).first().copy(versione = g.fold(Versione.ZERO) { a, v -> a.con(v.versione) })
        }
        return if (fuse.size < varianti.size) normale(fuse) else fuse.sortedWith(ORDINE)
    }

    fun voce(a: Voce, b: Voce): Voce =
        eliminazione(Voce((a.campi.keys + b.campi.keys).associateWith { normale(a.campi[it].orEmpty() + b.campi[it].orEmpty()) }))

    /**
     * Un'eliminazione vale solo se conosceva tutto il luogo. Se nel frattempo un altro telefono l'ha
     * modificato, i due fatti si contraddicono: si tiene il luogo e lo si chiede.
     */
    private fun eliminazione(v: Voce): Voce {
        val c = v.campi[Voce.CANCELLATO] ?: return v
        val tolta = c.firstOrNull { it.valore == Voce.VERO } ?: return v
        val nuove = v.campi.filterKeys { it != Voce.CANCELLATO }.values.flatten().filterNot { tolta.versione.copre(it.versione) }
        if (nuove.isEmpty()) return if (c.size == 1) Voce(mapOf(Voce.CANCELLATO to c)) else v
        val ultima = nuove.sortedWith(ORDINE).first()
        val viva = Variante(Voce.FALSO, nuove.fold(Versione.ZERO) { a, x -> a.con(x.versione) }, ultima.quando, ultima.da)
        return Voce(v.campi + (Voce.CANCELLATO to normale(c + viva)))
    }

    fun documenti(a: Documento, b: Documento): Documento {
        require(a.tipo == b.tipo)
        return Documento(a.tipo, (a.voci.keys + b.voci.keys).associateWith { k ->
            val x = a.voci[k]; val y = b.voci[k]
            if (x != null && y != null) voce(x, y) else eliminazione((x ?: y)!!)
        }.toSortedMap())
    }

    /**
     * Porta nel documento ciò che è cambiato sul telefono da [prima] ad [adesso]. Un valore che il
     * telefono non aveva mai visto non viene superato: se è diverso, resta un conflitto.
     */
    fun modificheLocali(doc: Documento, prima: Valori, adesso: Valori, io: Io, ora: Long): Documento {
        val voci = doc.voci.toMutableMap()
        for (k in prima.keys + adesso.keys) {
            val p = prima[k]; val a = adesso[k]
            if (p == a) continue
            val v = voci[k] ?: Voce(emptyMap())
            if (a == null) {
                // Chi elimina ha davanti il luogo intero, conflitti compresi: li supera tutti.
                voci[k] = Voce(mapOf(Voce.CANCELLATO to listOf(Variante(Voce.VERO, v.versione.dopo(io.id), ora, io.nome))))
                continue
            }
            val campi = v.campi.toMutableMap()
            val rinata = v.cancellata && p == null
            if (rinata) campi[Voce.CANCELLATO] = listOf(Variante(Voce.FALSO, v.versione.dopo(io.id), ora, io.nome))
            val base = if (rinata) v.versione else Versione.ZERO
            for (c in (p?.keys.orEmpty() + a.keys)) {
                val era = p?.get(c); val e = a[c]
                if (era == e) continue
                val note = campi[c].orEmpty()
                // La variante che il telefono mostrava: solo quella è superata dalla modifica.
                val vista = if (p == null) null else note.firstOrNull { it.valore == era } ?: note.singleOrNull()?.takeIf { era == null && it.valore == null }
                val mio = maxOf(note.maxOfOrNull { it.versione.conta[io.id] ?: 0 } ?: 0, base.conta[io.id] ?: 0)
                val nuova = Versione((vista?.versione ?: Versione.ZERO).con(base).conta + (io.id to mio + 1))
                campi[c] = normale(note.filter { it !== vista } + Variante(e, nuova, ora, io.nome))
            }
            voci[k] = Voce(campi)
        }
        return doc.copy(voci = voci.toSortedMap())
    }

    /** Valori corretti a mano nel file: stessa versione di quella nota, contenuto diverso. Sono una modifica nuova. */
    fun modificheAMano(noto: Documento, letto: Documento, io: Io, ora: Long): Documento = letto.copy(voci = letto.voci.mapValues { (k, v) ->
        val n = noto.voci[k] ?: return@mapValues v
        Voce(v.campi.mapValues campo@{ (c, varianti) ->
            val note = n.campi[c].orEmpty()
            normale(varianti.map { x ->
                val gemella = note.firstOrNull { it.versione == x.versione }
                if (gemella == null || gemella.valore == x.valore) x else x.copy(versione = x.versione.dopo(io.id), quando = ora, da = A_MANO)
            })
        })
    })

    const val A_MANO = "modifica a mano"

    /** La decisione di chi usa l'app: supera ogni variante, su ogni dispositivo. */
    fun decidi(doc: Documento, voce: String, campo: String, valore: JsonElement?, io: Io, ora: Long): Documento {
        val v = doc.voci[voce] ?: return doc
        val eliminare = campo == Voce.CANCELLATO && valore == Voce.VERO
        val prima = if (campo == Voce.CANCELLATO) v.versione else v.campi[campo].orEmpty().fold(Versione.ZERO) { a, x -> a.con(x.versione) }
        val scelta = listOf(Variante(valore, prima.dopo(io.id), ora, io.nome))
        return doc.copy(voci = doc.voci + (voce to if (eliminare) Voce(mapOf(campo to scelta)) else Voce(v.campi + (campo to scelta))))
    }

    /** I valori da usare sul telefono: in un conflitto resta quello che il telefono ha già. */
    fun perIlTelefono(doc: Documento, adesso: Valori): Valori {
        val r = LinkedHashMap<String, Map<String, JsonElement>>()
        for ((k, v) in doc.voci) {
            val qui = adesso[k]
            val c = v.campi[Voce.CANCELLATO].orEmpty()
            val via = if (c.size > 1) qui == null else v.cancellata
            if (via) continue
            val campi = LinkedHashMap<String, JsonElement>()
            for ((n, varianti) in v.campi) {
                if (n == Voce.CANCELLATO) continue
                val scelta = if (varianti.size > 1) varianti.firstOrNull { it.valore == qui?.get(n) } ?: varianti.first() else varianti.first()
                scelta.valore?.let { campi[n] = it }
            }
            r[k] = campi
        }
        return r
    }

    fun conflitti(doc: Documento, io: Io): List<Conflitto> = doc.voci.flatMap { (k, v) ->
        val el = v.campi[Voce.CANCELLATO]
        if (el != null && el.size > 1) return@flatMap listOf(Conflitto(doc.tipo, k, Voce.CANCELLATO, el, el.indexOfFirst { it.valore == Voce.FALSO }.coerceAtLeast(0), Perche.NON_PERDERE, nome(v)))
        v.campi.filterValues { it.size > 1 }.map { (c, varianti) -> proponi(doc.tipo, k, c, varianti, io).copy(nome = nome(v)) }
    }

    private fun nome(v: Voce): String? = (v.campi["name"]?.firstNotNullOfOrNull { it.valore } as? JsonPrimitive)?.content

    private fun proponi(tipo: Tipo, voce: String, campo: String, v: Campo, io: Io): Conflitto {
        fun parole(x: Variante) = (x.valore as? JsonPrimitive)?.takeIf { it.isString }?.content
        // Una nota che contiene l'altra: tenerla non perde nulla.
        val testi = v.map(::parole)
        if (testi.all { it != null }) {
            val i = testi.indexOfFirst { t -> testi.all { t!!.contains(it!!) } }
            if (i >= 0) return Conflitto(tipo, voce, campo, v, i, Perche.CONTIENE_ALTRA)
        }
        val pieni = v.indices.filter { v[it].valore != null && v[it].valore != JsonNull }
        if (pieni.size == 1) return Conflitto(tipo, voce, campo, v, pieni[0], Perche.NON_PERDERE)
        if (tipo == Tipo.IMPOSTAZIONI) {
            // Un telefono appena collegato prende le impostazioni che gli altri usano già.
            val altri = v.indices.filter { i -> v[i].versione.conta.keys.any { it != io.id } }
            if (altri.size == 1) return Conflitto(tipo, voce, campo, v, altri[0], Perche.GIA_IN_CARTELLA)
        }
        return Conflitto(tipo, voce, campo, v, 0, Perche.PIU_RECENTE)
    }
}
