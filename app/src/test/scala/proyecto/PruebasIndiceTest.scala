package proyecto

import org.junit.runner.RunWith
import org.scalatest.funsuite.AnyFunSuite
import org.scalatestplus.junit.JUnitRunner
import proyecto.Similitud._
import proyecto.SimilitudPar._

/**
 * Cinco pruebas propias por cada función de la parte B: similitudes,
 * indiceInvertido, parejasCandidatas, ranking, detectarDirecto,
 * detectarConIndice, indiceInvertidoPar, detectarDirectoPar y
 * detectarConIndicePar.
 *
 * Los valores esperados están calculados a mano, con k = 2 en los documentos
 * de ejemplo. Las pruebas con corpus al azar comparan una versión contra otra,
 * así que no dependen de qué números salgan.
 */
@RunWith(classOf[JUnitRunner])
class PruebasIndiceTest extends AnyFunSuite {

  val ga: Fragmento = Vector("a")
  val gb: Fragmento = Vector("b")
  val gc: Fragmento = Vector("c")
  val gd: Fragmento = Vector("d")

  def doc(id: String, texto: String): Documento = (id, texto.split(" ").toVector)

  // Con k = 2: A = {ab, bc, cd}, B = {ab, bc, ce}, C = {xy, yz, zw}.
  // Jaccard(A, B) = 2 / 4 = 0.5; las otras dos parejas dan 0.
  val dA: Documento = doc("A", "a b c d")
  val dB: Documento = doc("B", "a b c e")
  val dC: Documento = doc("C", "x y z w")
  val abc: Corpus = Vector(dA, dB, dC)

  // 40 documentos que no comparten ninguna palabra: ningún fragmento repetido.
  val disjuntos: Corpus =
    Vector.tabulate(40)(i => ("D" + i, Vector.tabulate(6)(j => "w" + i + "_" + j)))

  // ---------------------------------------------------------------------------
  // similitudes
  // ---------------------------------------------------------------------------

  test("similitudes: sin parejas no hay mediciones") {
    assert(similitudes(Vector(Set(ga), Set(ga)), Vector()) == Vector())
  }
  test("similitudes: dos huellas iguales dan 1.0") {
    val hs: Vector[Huella] = Vector(Set(ga, gb), Set(ga, gb))
    assert(similitudes(hs, Vector((0, 1))) == Vector((0, 1, 1.0)))
  }
  test("similitudes: conserva el orden de las parejas que recibe") {
    val hs: Vector[Huella] = Vector(Set(ga, gb), Set(ga), Set(gc))
    val ps: Vector[Pareja] = Vector((1, 2), (0, 1), (0, 2))
    assert(similitudes(hs, ps) ==
      Vector((1, 2, 0.0), (0, 1, 0.5), (0, 2, 0.0)))
  }
  test("similitudes: huellas vacias dan 0.0") {
    val hs: Vector[Huella] = Vector(Set(), Set(), Set(ga))
    assert(similitudes(hs, Vector((0, 1), (0, 2))) ==
      Vector((0, 1, 0.0), (0, 2, 0.0)))
  }
  test("similitudes: una medicion por pareja y todas entre 0 y 1") {
    val hs = huellas(corpusAlAzar(8, 20, 5), 2)
    val ms = similitudes(hs, parejas(8))
    assert(ms.length == 28)
    assert(ms.forall(m => m._1 < m._2 && m._3 >= 0.0 && m._3 <= 1.0))
  }

  // ---------------------------------------------------------------------------
  // indiceInvertido
  // ---------------------------------------------------------------------------

  test("indiceInvertido: sin huellas el indice esta vacio") {
    assert(indiceInvertido(Vector()) == Map())
  }
  test("indiceInvertido: un solo documento") {
    assert(indiceInvertido(Vector(Set(ga, gb))) ==
      Map(ga -> Set(0), gb -> Set(0)))
  }
  test("indiceInvertido: un fragmento compartido junta los documentos") {
    val hs: Vector[Huella] = Vector(Set(ga), Set(ga, gb))
    assert(indiceInvertido(hs) == Map(ga -> Set(0, 1), gb -> Set(1)))
  }
  test("indiceInvertido: un documento vacio no aparece pero ocupa posicion") {
    val hs: Vector[Huella] = Vector(Set(), Set(ga), Set())
    assert(indiceInvertido(hs) == Map(ga -> Set(1)))
  }
  test("indiceInvertido: las claves son la union de las huellas") {
    val hs = huellas(corpusAlAzar(12, 15, 4), 2)
    val idx = indiceInvertido(hs)
    assert(idx.keySet == hs.flatten.toSet)
    assert(idx.values.map(_.size).sum == hs.map(_.size).sum)
    assert(hs.indices.forall(i => hs(i).forall(g => idx(g).contains(i))))
  }

  // ---------------------------------------------------------------------------
  // parejasCandidatas
  // ---------------------------------------------------------------------------

  test("parejasCandidatas: indice vacio no tiene parejas") {
    assert(parejasCandidatas(Map()) == Vector())
  }
  test("parejasCandidatas: un fragmento en un solo documento no genera nada") {
    assert(parejasCandidatas(Map(ga -> Set(0), gb -> Set(3))) == Vector())
  }
  test("parejasCandidatas: tres documentos que comparten dan tres parejas") {
    assert(parejasCandidatas(Map(ga -> Set(0, 1, 2))) ==
      Vector((0, 1), (0, 2), (1, 2)))
  }
  test("parejasCandidatas: sin repetidas y en orden") {
    val idx: Indice = Map(ga -> Set(2, 3), gb -> Set(0, 3),
      gc -> Set(0, 1), gd -> Set(0, 1))
    assert(parejasCandidatas(idx) == Vector((0, 1), (0, 3), (2, 3)))
  }
  test("parejasCandidatas: son exactamente las parejas con Jaccard mayor que 0") {
    val corpus: Corpus = Vector(doc("0", "a b c d"), doc("1", "b c d e"),
      doc("2", "x y z w"), doc("3", "c d e f"), doc("4", "p q r s"))
    val azar: Corpus = corpusAlAzar(10, 6, 12)
    Vector(corpus, azar).foreach { c =>
      val hs = huellas(c, 2)
      val cands = parejasCandidatas(indiceInvertido(hs))
      assert(parejas(c.length).forall { case (i, j) =>
        cands.contains((i, j)) == (jaccard(hs(i), hs(j)) > 0.0)
      })
    }
  }

  // ---------------------------------------------------------------------------
  // ranking
  // ---------------------------------------------------------------------------

  val ms: Vector[Medicion] = Vector((0, 1, 0.4), (0, 2, 0.1), (1, 2, 0.9))

  test("ranking: sin mediciones no hay ranking") {
    assert(ranking(Vector(), 0.0, 5) == Vector())
  }
  test("ranking: el umbral descarta las menores y deja la igual") {
    assert(ranking(ms, 0.4, 10) == Vector((1, 2, 0.9), (0, 1, 0.4)))
  }
  test("ranking: el empate se resuelve por i y luego por j") {
    val empates: Vector[Medicion] =
      Vector((1, 2, 0.5), (0, 3, 0.5), (0, 1, 0.5))
    assert(ranking(empates, 0.0, 10) ==
      Vector((0, 1, 0.5), (0, 3, 0.5), (1, 2, 0.5)))
  }
  test("ranking: p trunca, p cero es vacio y p grande deja todo") {
    assert(ranking(ms, 0.0, 1) == Vector((1, 2, 0.9)))
    assert(ranking(ms, 0.0, 0) == Vector())
    assert(ranking(ms, 0.0, 100).length == 3)
  }
  test("ranking: no depende del orden en que llegan las mediciones") {
    assert(ranking(ms.reverse, 0.0, 10) == ranking(ms, 0.0, 10))
  }

  // ---------------------------------------------------------------------------
  // detectarDirecto
  // ---------------------------------------------------------------------------

  test("detectarDirecto: corpus vacio") {
    assert(detectarDirecto(Vector(), 2, 0.1, 5) == Vector())
  }
  test("detectarDirecto: un solo documento no tiene parejas") {
    assert(detectarDirecto(Vector(dA), 2, 0.1, 5) == Vector())
  }
  test("detectarDirecto: A y B dan 0.5 y C no se parece a nadie") {
    assert(detectarDirecto(abc, 2, 0.1, 5) == Vector((0, 1, 0.5)))
  }
  test("detectarDirecto: un umbral alto deja el ranking vacio") {
    assert(detectarDirecto(abc, 2, 0.9, 5) == Vector())
  }
  test("detectarDirecto: p corta el ranking despues de ordenar") {
    val c: Corpus = Vector(dA, ("A2", dA._2), dB)
    assert(detectarDirecto(c, 2, 0.1, 5) ==
      Vector((0, 1, 1.0), (0, 2, 0.5), (1, 2, 0.5)))
    assert(detectarDirecto(c, 2, 0.1, 1) == Vector((0, 1, 1.0)))
    assert(detectarDirecto(c, 2, 0.1, 2) == Vector((0, 1, 1.0), (0, 2, 0.5)))
  }

  // ---------------------------------------------------------------------------
  // detectarConIndice
  // ---------------------------------------------------------------------------

  test("detectarConIndice: corpus vacio") {
    assert(detectarConIndice(Vector(), 2, 0.1, 5) == Vector())
  }
  test("detectarConIndice: A y B dan 0.5") {
    assert(detectarConIndice(abc, 2, 0.1, 5) == Vector((0, 1, 0.5)))
  }
  test("detectarConIndice: sin fragmentos compartidos no hay resultados") {
    assert(detectarConIndice(disjuntos, 2, 0.1, 5) == Vector())
  }
  test("detectarConIndice: da lo mismo que la directa con copias parciales") {
    val c = corpusConCopias(10, 30, 8, 3, 0.7)
    assert(detectarConIndice(c, 3, 0.2, 20) == detectarDirecto(c, 3, 0.2, 20))
    assert(detectarConIndice(c, 3, 0.05, 4) == detectarDirecto(c, 3, 0.05, 4))
  }
  test("detectarConIndice: documentos mas cortos que k no dan resultados") {
    val c: Corpus = Vector(doc("x", "a b"), doc("y", "a b"), doc("z", "a"))
    assert(detectarConIndice(c, 5, 0.1, 5) == Vector())
    assert(detectarDirecto(c, 5, 0.1, 5) == Vector())
  }

  // ---------------------------------------------------------------------------
  // indiceInvertidoPar
  // ---------------------------------------------------------------------------

  test("indiceInvertidoPar: sin huellas el indice esta vacio") {
    assert(indiceInvertidoPar(Vector()) == Map())
  }
  test("indiceInvertidoPar: un solo documento") {
    assert(indiceInvertidoPar(Vector(Set(ga, gb))) ==
      Map(ga -> Set(0), gb -> Set(0)))
  }
  test("indiceInvertidoPar: la mitad derecha conserva sus posiciones") {
    val hs: Vector[Huella] =
      Vector.tabulate(40)(i => Set(Vector("u" + i), Vector("comun")))
    val idx = indiceInvertidoPar(hs)
    assert(idx(Vector("u39")) == Set(39))
    assert(idx(Vector("u20")) == Set(20))
    assert(idx(Vector("comun")) == (0 until 40).toSet)
    assert(idx == indiceInvertido(hs))
  }
  test("indiceInvertidoPar: da lo mismo que la secuencial en varios tamanos") {
    Vector(0, 1, 2, 15, 16, 17, 33, 100, 257).foreach { n =>
      val hs = huellas(corpusAlAzar(n, 12, 6), 2)
      assert(indiceInvertidoPar(hs) == indiceInvertido(hs))
    }
  }
  test("indiceInvertidoPar: un fragmento en documentos de ambos lados") {
    val g: Fragmento = Vector("raro")
    val hs: Vector[Huella] = Vector.tabulate(70) { i =>
      if (i == 0 || i == 35 || i == 69) Set(g, Vector("p" + i)) else Set(Vector("p" + i))
    }
    assert(indiceInvertidoPar(hs)(g) == Set(0, 35, 69))
    assert(indiceInvertidoPar(hs) == indiceInvertido(hs))
  }

  // ---------------------------------------------------------------------------
  // detectarDirectoPar
  // ---------------------------------------------------------------------------

  test("detectarDirectoPar: corpus vacio") {
    assert(detectarDirectoPar(Vector(), 2, 0.1, 5, 2) == Vector())
  }
  test("detectarDirectoPar: A y B dan 0.5") {
    assert(detectarDirectoPar(abc, 2, 0.1, 5, 1) == Vector((0, 1, 0.5)))
  }
  test("detectarDirectoPar: da lo mismo que la secuencial con varios cortes") {
    val c = corpusConCopias(30, 30, 10, 5, 0.8)
    val esperado = detectarDirecto(c, 3, 0.1, 15)
    Vector(1, 2, 7, 50, 100000).foreach { corte =>
      assert(detectarDirectoPar(c, 3, 0.1, 15, corte) == esperado)
    }
  }
  test("detectarDirectoPar: corte cero termina y da lo mismo") {
    val c = corpusConCopias(10, 20, 6, 2, 0.9)
    assert(detectarDirectoPar(c, 2, 0.1, 10, 0) == detectarDirecto(c, 2, 0.1, 10))
  }
  test("detectarDirectoPar: respeta umbral y p") {
    val c: Corpus = Vector(dA, ("A2", dA._2), dB)
    assert(detectarDirectoPar(c, 2, 0.6, 5, 1) == Vector((0, 1, 1.0)))
    assert(detectarDirectoPar(c, 2, 0.1, 2, 1) ==
      Vector((0, 1, 1.0), (0, 2, 0.5)))
  }

  // ---------------------------------------------------------------------------
  // detectarConIndicePar
  // ---------------------------------------------------------------------------

  test("detectarConIndicePar: corpus vacio") {
    assert(detectarConIndicePar(Vector(), 2, 0.1, 5, 2) == Vector())
  }
  test("detectarConIndicePar: A y B dan 0.5") {
    assert(detectarConIndicePar(abc, 2, 0.1, 5, 1) == Vector((0, 1, 0.5)))
  }
  test("detectarConIndicePar: sin candidatas y con mas documentos que la base") {
    assert(detectarConIndicePar(disjuntos, 2, 0.1, 5, 2) == Vector())
  }
  test("detectarConIndicePar: las cuatro versiones coinciden con corpus grande") {
    val c = corpusConCopias(60, 40, 20, 10, 0.8)
    val esperado = detectarDirecto(c, 3, 0.2, 30)
    assert(detectarConIndice(c, 3, 0.2, 30) == esperado)
    assert(detectarDirectoPar(c, 3, 0.2, 30, 4) == esperado)
    assert(detectarConIndicePar(c, 3, 0.2, 30, 4) == esperado)
  }
  test("detectarConIndicePar: da lo mismo con cualquier corte") {
    val c = corpusConCopias(40, 25, 8, 6, 0.6)
    val esperado = detectarConIndice(c, 2, 0.1, 25)
    Vector(0, 1, 3, 20, 100000).foreach { corte =>
      assert(detectarConIndicePar(c, 2, 0.1, 25, corte) == esperado)
    }
  }
}
