package proyecto

import org.junit.runner.RunWith
import org.scalatest.funsuite.AnyFunSuite
import org.scalatestplus.junit.JUnitRunner
import proyecto.Similitud._
import proyecto.SimilitudPar._

@RunWith(classOf[JUnitRunner])
class PruebasHuellasTest extends AnyFunSuite {

  val g: Fragmento = Vector("g")
  val h: Fragmento = Vector("h")
  val hs: Vector[Huella] = Vector(Set(g), Set(g, h), Set(h))
  def doc(texto: String): Documento = ("x", texto.split(" ").toVector)
  val corpus: Corpus = Vector(doc("a b c d"), doc("a b c e"), doc("x y z"))

  test("normalizar: cadena vacia") {
    assert(normalizar("") == Vector())
  }
  test("normalizar: solo signos") {
    assert(normalizar("... !!! ??") == Vector())
  }
  test("normalizar: conserva digitos") {
    assert(normalizar("Sala 302, piso 3") == Vector("sala", "302", "piso", "3"))
  }
  test("normalizar: el guion separa") {
    assert(normalizar("bien-estar") == Vector("bien", "estar"))
  }
  test("normalizar: saltos y tabuladores") {
    assert(normalizar("uno\n\tDOS   tres") == Vector("uno", "dos", "tres"))
  }

  test("fragmentos: vector vacio") {
    assert(fragmentos(Vector(), 2) == Vector())
  }
  test("fragmentos: menos de k palabras") {
    assert(fragmentos(Vector("a", "b"), 3) == Vector())
  }
  test("fragmentos: exactamente k palabras") {
    assert(fragmentos(Vector("a", "b"), 2) == Vector(Vector("a", "b")))
  }
  test("fragmentos: k igual a 1") {
    assert(fragmentos(Vector("a", "b"), 1) == Vector(Vector("a"), Vector("b")))
  }
  test("fragmentos: conserva repetidos") {
    assert(fragmentos(Vector("a", "a", "a"), 2) == Vector(Vector("a", "a"), Vector("a", "a")))
  }

  test("huella: documento vacio") {
    assert(huella(("v", Vector()), 2) == Set())
  }
  test("huella: quita repetidos") {
    assert(huella(doc("a a a a"), 2) == Set(Vector("a", "a")))
  }
  test("huella: sin repetidos tiene t - k + 1") {
    assert(huella(doc("a b c d e"), 2).size == 4)
  }
  test("huella: k mayor que t") {
    assert(huella(doc("a b"), 5).isEmpty)
  }
  test("huella: patron alternado") {
    assert(huella(doc("a b a b a"), 2) == Set(Vector("a", "b"), Vector("b", "a")))
  }

  test("huellas: corpus vacio") {
    assert(huellas(Vector(), 2) == Vector())
  }
  test("huellas: una por documento") {
    assert(huellas(corpus, 2).length == 3)
  }
  test("huellas: conserva el orden") {
    assert(huellas(corpus, 3)(2) == Set(Vector("x", "y", "z")))
  }
  test("huellas: documentos cortos dan vacio") {
    assert(huellas(corpus, 10).forall(_.isEmpty))
  }
  test("huellas: documentos iguales") {
    val hs = huellas(Vector(doc("m n o"), doc("m n o")), 2)
    assert(hs(0) == hs(1))
  }

  test("jaccard: dos vacias") {
    assert(jaccard(Set(), Set()) == 0.0)
  }
  test("jaccard: una vacia") {
    assert(jaccard(Set(Vector("a")), Set()) == 0.0)
  }
  test("jaccard: iguales") {
    assert(jaccard(Set(Vector("a")), Set(Vector("a"))) == 1.0)
  }
  test("jaccard: subconjunto") {
    assert(jaccard(Set(Vector("a")), Set(Vector("a"), Vector("b"))) == 0.5)
  }
  test("jaccard: un comun de tres") {
    assert(math.abs(jaccard(Set(Vector("a"), Vector("b")), Set(Vector("b"), Vector("c"))) - 1.0 / 3) < 1e-9)
  }

  test("huellasPar: corpus vacio") {
    assert(huellasPar(Vector(), 2) == Vector())
  }
  test("huellasPar: un documento") {
    assert(huellasPar(Vector(doc("a b")), 2) == Vector(Set(Vector("a", "b"))))
  }
  test("huellasPar: cantidad impar") {
    assert(huellasPar(corpus, 2) == huellas(corpus, 2))
  }
  test("huellasPar: documentos cortos") {
    assert(huellasPar(corpus, 9) == Vector.fill(3)(Set[Fragmento]()))
  }
  test("huellasPar: corpus al azar") {
    val c = corpusAlAzar(15, 40, 6)
    assert(huellasPar(c, 3) == huellas(c, 3))
  }

  test("parejas: cero documentos") {
    assert(parejas(0) == Vector())
  }
  test("parejas: un documento") {
    assert(parejas(1) == Vector())
  }
  test("parejas: dos documentos") {
    assert(parejas(2) == Vector((0, 1)))
  }
  test("parejas: tres en orden") {
    assert(parejas(3) == Vector((0, 1), (0, 2), (1, 2)))
  }
  test("parejas: veinte documentos") {
    assert(parejas(20).distinct.length == 190 && parejas(20).forall(p => p._1 < p._2))
  }

  test("similitudesPar: sin parejas") {
    assert(similitudesPar(hs, Vector(), 4) == Vector())
  }
  test("similitudesPar: corte uno") {
    assert(similitudesPar(hs, parejas(3), 1) == similitudes(hs, parejas(3)))
  }
  test("similitudesPar: corte cero termina") {
    assert(similitudesPar(hs, parejas(3), 0) == similitudes(hs, parejas(3)))
  }
  test("similitudesPar: corte grande") {
    assert(similitudesPar(hs, parejas(3), 100) == similitudes(hs, parejas(3)))
  }
  test("similitudesPar: una pareja") {
    assert(similitudesPar(hs, Vector((0, 1)), 1) == Vector((0, 1, 0.5)))
  }

  test("fusionar: dos vacios") {
    assert(fusionar(Map(), Map()) == Map())
  }
  test("fusionar: izquierdo vacio") {
    assert(fusionar(Map(), Map(g -> Set(1))) == Map(g -> Set(1)))
  }
  test("fusionar: claves distintas") {
    assert(fusionar(Map(g -> Set(0)), Map(h -> Set(1))) == Map(g -> Set(0), h -> Set(1)))
  }
  test("fusionar: une conjuntos") {
    assert(fusionar(Map(g -> Set(0, 1)), Map(g -> Set(1, 2))) == Map(g -> Set(0, 1, 2)))
  }
  test("fusionar: mismo indice") {
    assert(fusionar(Map(g -> Set(4)), Map(g -> Set(4))) == Map(g -> Set(4)))
  }
}