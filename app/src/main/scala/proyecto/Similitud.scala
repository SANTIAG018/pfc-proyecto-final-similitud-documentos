package proyecto

import scala.util.Random

/**
 * Detección de similitud entre documentos — versión secuencial.
 */
object Similitud {

  type Fragmento = Vector[String]
  type Documento = (String, Vector[String])
  type Corpus = Vector[Documento]
  type Huella = Set[Fragmento]
  type Indice = Map[Fragmento, Set[Int]]
  type Pareja = (Int, Int)
  type Medicion = (Int, Int, Double)

  // ---------------------------------------------------------------------------
  // Generación de entradas (ya implementadas, no se modifican)
  // ---------------------------------------------------------------------------

  val random = new Random()

  def documentoAlAzar(id: String, t: Int, v: Int): Documento =
    (id, Vector.fill(t)("p" + random.nextInt(v)))

  def corpusAlAzar(n: Int, t: Int, v: Int): Corpus =
    Vector.tabulate(n)(i => documentoAlAzar("D" + i, t, v))

  def copiaParcial(d: Documento, id: String, f: Double, v: Int): Documento = {
    val tomadas = (d._2.length * f).toInt
    (id, d._2.take(tomadas) ++
      Vector.fill(d._2.length - tomadas)("p" + random.nextInt(v)))
  }

  def corpusConCopias(n: Int, t: Int, v: Int, c: Int, f: Double): Corpus = {
    val base = corpusAlAzar(n, t, v)
    base ++ Vector.tabulate(c)(i => copiaParcial(base(i), "C" + i, f, v))
  }

  // ---------------------------------------------------------------------------
  // Exploración de entradas (ya implementadas, no se modifican)
  // ---------------------------------------------------------------------------

  def idDoc(d: Documento): String = d._1

  def palabrasDoc(d: Documento): Vector[String] = d._2

  def largoDoc(d: Documento): Int = d._2.length

  // ---------------------------------------------------------------------------
  // PARTE A (Persona A)
  // ---------------------------------------------------------------------------

  def normalizar(texto: String): Vector[String] = {
    texto.toLowerCase
      .map(c => if (c.isLetterOrDigit) c else ' ')
      .split("\\s+")
      .filter(_.nonEmpty)
      .toVector
  }

  def fragmentos(ts: Vector[String], k: Int): Vector[Fragmento] = {
    if (ts.length < k) Vector()
    else ts.take(k) +: fragmentos(ts.tail, k)
  }

  def huella(d: Documento, k: Int): Huella = {
    fragmentos(d._2, k).toSet
  }

  def huellas(c: Corpus, k: Int): Vector[Huella] = {
    c.map(d => huella(d, k))
  }

  def jaccard(h1: Huella, h2: Huella): Double = {
    val inter = (h1 intersect h2).size
    val union = h1.size + h2.size - inter
    if (union == 0) 0.0 else inter.toDouble / union
  }

  // ---------------------------------------------------------------------------
  //  Esto lo hizo juan polania solo que en su pc estaba mi cuenta de git
  // ---------------------------------------------------------------------------

  def parejas(n: Int): Vector[Pareja] = {
    for {
      i <- Vector.range(0, n)
      j <- Vector.range(i + 1, n)
    } yield (i, j)
  }

  def similitudes(hs: Vector[Huella], ps: Vector[Pareja]): Vector[Medicion] = {
    ps.map { case (i, j) => (i, j, jaccard(hs(i), hs(j))) }
  }

  def indiceInvertido(hs: Vector[Huella]): Indice = {
    hs.zipWithIndex.foldLeft(Map[Fragmento, Set[Int]]()) {
      case (acc, (h, i)) =>
        h.foldLeft(acc)((m, g) => m.updated(g, m.getOrElse(g, Set[Int]()) + i))
    }
  }

  def parejasCandidatas(idx: Indice): Vector[Pareja] = {
    idx.values.toVector.flatMap { s =>
      val v = s.toVector
      for {
        i <- v
        j <- v
        if i < j
      } yield (i, j)
    }.distinct.sorted
  }

  def ranking(ss: Vector[Medicion], umbral: Double, p: Int): Vector[Medicion] = {
    ss.filter(m => m._3 >= umbral)
      .sortBy(m => (-m._3, m._1, m._2))
      .take(p)
  }

  def detectarDirecto(c: Corpus, k: Int, umbral: Double,
                      p: Int): Vector[Medicion] = {
    val hs = huellas(c, k)
    ranking(similitudes(hs, parejas(c.length)), umbral, p)
  }

  def detectarConIndice(c: Corpus, k: Int, umbral: Double,
                        p: Int): Vector[Medicion] = {
    val hs = huellas(c, k)
    ranking(similitudes(hs, parejasCandidatas(indiceInvertido(hs))), umbral, p)
  }
}