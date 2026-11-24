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
  // PARTE B (Persona B)
  // ---------------------------------------------------------------------------

  def parejas(n: Int): Vector[Pareja] = ???

  def similitudes(hs: Vector[Huella], ps: Vector[Pareja]): Vector[Medicion] = ???

  def indiceInvertido(hs: Vector[Huella]): Indice = ???

  def parejasCandidatas(idx: Indice): Vector[Pareja] = ???

  def ranking(ss: Vector[Medicion], umbral: Double, p: Int): Vector[Medicion] = ???

  def detectarDirecto(c: Corpus, k: Int, umbral: Double,
                      p: Int): Vector[Medicion] = ???

  def detectarConIndice(c: Corpus, k: Int, umbral: Double,
                        p: Int): Vector[Medicion] = ???
}