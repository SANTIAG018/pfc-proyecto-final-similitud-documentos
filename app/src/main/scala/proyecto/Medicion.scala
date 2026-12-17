package proyecto

import java.util.Locale
import Similitud._
import SimilitudPar._

/**
 * Mediciones para el informe de paralelización. Imprime las tablas ya en
 * formato Markdown, listas para pegar en docs/Paralelizacion.md.
 *
 * Se corre desde el IDE (botón de ejecutar junto a `main`) y recibe, todos
 * opcionales y en este orden: t, v, k, corte, corridas.
 *
 *   t         palabras por documento                 (por defecto 500)
 *   v         tamaño del vocabulario                 (por defecto 40)
 *   k         palabras por fragmento                 (por defecto 4)
 *   corte     tamaño por debajo del cual no se parte (por defecto 1000)
 *   corridas  corridas medidas de cada punto         (por defecto 15)
 *
 * Cada punto se calienta 5 veces antes de medir, y se reporta la mediana de
 * las corridas: la primera corrida de la JVM paga la compilación, y la mediana
 * se deja arrastrar menos que el promedio por una pausa del recolector.
 */
object Medicion {

  val calentamiento = 5
  val tamanos: Vector[Int] = Vector(50, 100, 200, 400)

  def mediana(xs: Vector[Double]): Double = {
    val s = xs.sorted
    s(s.length / 2)
  }

  /** Tiempo en ms de una ejecución, y un valor que usa el resultado. */
  def unaMedicion(f: => Any): (Double, Int) = {
    val t0 = System.nanoTime()
    val r = f
    val dt = (System.nanoTime() - t0) / 1e6
    (dt, r.hashCode)
  }

  def medir(f: => Any, corridas: Int): Double = {
    val _ = Vector.fill(calentamiento)(unaMedicion(f))
    mediana(Vector.fill(corridas)(unaMedicion(f)).map(_._1))
  }

  def f1(x: Double): String = "%.1f".formatLocal(Locale.ROOT, x)
  def f2(x: Double): String = "%.2f".formatLocal(Locale.ROOT, x)
  def f3(x: Double): String = "%.3f".formatLocal(Locale.ROOT, x)

  /** Porcentaje de tiempo que se ahorra: (secuencial - paralela) / secuencial. */
  def ahorro(seq: Double, par: Double): Double = (seq - par) / seq * 100.0

  def main(args: Array[String]): Unit = {
    def arg(i: Int, porDefecto: Int): Int =
      if (args.length > i) args(i).toInt else porDefecto

    val t = arg(0, 500)
    val v = arg(1, 40)
    val k = arg(2, 4)
    val corte = arg(3, 1000)
    val corridas = arg(4, 15)
    val umbral = 0.2
    val p = 20
    val nucleos = Runtime.getRuntime.availableProcessors

    // n documentos en total: un 10 % son copias parciales (80 %) de otros.
    def corpus(n: Int): Corpus =
      corpusConCopias(n - n / 10, t, v, n / 10, 0.8)

    val corpora: Map[Int, Corpus] = tamanos.map(n => (n, corpus(n))).toMap

    println("## Condiciones de la medición\n")
    println("| Parámetro | Valor |")
    println("|---|---|")
    println("| Palabras por documento, `t` | " + t + " |")
    println("| Vocabulario, `v` | " + v + " |")
    println("| Tamaño de fragmento, `k` | " + k + " |")
    println("| Corte | " + corte + " |")
    println("| Umbral / p | " + umbral + " / " + p + " |")
    println("| Núcleos de la máquina | " + nucleos + " |")
    println("| Versión de la JVM | " + System.getProperty("java.version") + " |")
    println("| Corridas por punto | " + corridas + " (mediana), " +
      calentamiento + " de calentamiento |")

    println("\n## Tabla 1: directa contra directa paralela\n")
    println("| Docs `n` | Secuencial (ms) | Paralela (ms) | " +
      "Aceleración (%) | Speedup | Iguales |")
    println("|---|---|---|---|---|---|")
    tamanos.foreach { n =>
      val c = corpora(n)
      val s = medir(detectarDirecto(c, k, umbral, p), corridas)
      val pa = medir(detectarDirectoPar(c, k, umbral, p, corte), corridas)
      val iguales = detectarDirecto(c, k, umbral, p) ==
        detectarDirectoPar(c, k, umbral, p, corte)
      println("| " + n + " | " + f1(s) + " | " + f1(pa) + " | " +
        f1(ahorro(s, pa)) + " | " + f2(s / pa) + " | " + iguales + " |")
    }

    println("\n## Tabla 2: directa contra con índice (secuenciales)\n")
    println("| Docs `n` | Parejas totales | Candidatas | Supervivencia (%) | " +
      "Directo (ms) | Con índice (ms) |")
    println("|---|---|---|---|---|---|")
    tamanos.foreach { n =>
      val c = corpora(n)
      val total = parejas(n).length
      val cands = parejasCandidatas(indiceInvertido(huellas(c, k))).length
      val d = medir(detectarDirecto(c, k, umbral, p), corridas)
      val i = medir(detectarConIndice(c, k, umbral, p), corridas)
      println("| " + n + " | " + total + " | " + cands + " | " +
        f2(cands * 100.0 / total) + " | " + f1(d) + " | " + f1(i) + " |")
    }

    println("\n## Tabla 3: con índice, secuencial contra paralela\n")
    println("| Docs `n` | Con índice (ms) | Con índice paralela (ms) | " +
      "Aceleración (%) | Speedup | Iguales |")
    println("|---|---|---|---|---|---|")
    tamanos.foreach { n =>
      val c = corpora(n)
      val s = medir(detectarConIndice(c, k, umbral, p), corridas)
      val pa = medir(detectarConIndicePar(c, k, umbral, p, corte), corridas)
      val iguales = detectarConIndice(c, k, umbral, p) ==
        detectarConIndicePar(c, k, umbral, p, corte)
      println("| " + n + " | " + f1(s) + " | " + f1(pa) + " | " +
        f1(ahorro(s, pa)) + " | " + f2(s / pa) + " | " + iguales + " |")
    }

    println("\n## Tabla 6: cada etapa, secuencial y paralela, según n\n")
    println("| Docs `n` | huellas | huellasPar | similitudes | similitudesPar | " +
      "indiceInvertido | indiceInvertidoPar |")
    println("|---|---|---|---|---|---|---|")
    tamanos.foreach { n =>
      val c = corpora(n)
      val h = huellas(c, k)
      val ps = parejas(n)
      println("| " + n + " | " + f2(medir(huellas(c, k), corridas)) + " | " +
        f2(medir(huellasPar(c, k), corridas)) + " | " +
        f2(medir(similitudes(h, ps), corridas)) + " | " +
        f2(medir(similitudesPar(h, ps, corte), corridas)) + " | " +
        f2(medir(indiceInvertido(h), corridas)) + " | " +
        f2(medir(indiceInvertidoPar(h), corridas)) + " |")
    }

    println("\n## Tabla 4: efecto del corte, con n = " + tamanos.last + "\n")
    println("| Corte | Directo paralelo (ms) | Con índice paralelo (ms) |")
    println("|---|---|---|")
    val cm = corpora(tamanos.last)
    Vector(1, 100, 500, 1000, 5000, 20000, 100000).foreach { ct =>
      val d = medir(detectarDirectoPar(cm, k, umbral, p, ct), corridas)
      val i = medir(detectarConIndicePar(cm, k, umbral, p, ct), corridas)
      println("| " + ct + " | " + f1(d) + " | " + f1(i) + " |")
    }

    println("\n## Tabla 5: parejas candidatas según `v` y `k`, con n = 200\n")
    println("| `v` | `k` | Parejas totales | Candidatas | " +
      "Supervivencia medida (%) | Supervivencia del modelo (%) |")
    println("|---|---|---|---|---|---|")
    val n5 = 200
    Vector(20, 100, 500).foreach { v5 =>
      Vector(2, 3, 4).foreach { k5 =>
        val c5 = corpusConCopias(n5 - n5 / 10, t, v5, n5 / 10, 0.8)
        val total = parejas(n5).length
        val cands = parejasCandidatas(indiceInvertido(huellas(c5, k5))).length
        // Modelo: lambda = (t - k + 1)^2 / v^k fragmentos compartidos en
        // promedio, y la pareja es candidata si comparte al menos uno.
        val lambda = math.pow(t - k5 + 1, 2) / math.pow(v5, k5)
        val modelo = (1.0 - math.exp(-lambda)) * 100.0
        println("| " + v5 + " | " + k5 + " | " + total + " | " + cands +
          " | " + f2(cands * 100.0 / total) + " | " + f2(modelo) + " |")
      }
    }

    println("\n## Perfil por etapas de la solución con índice, n = " +
      tamanos.last + "\n")
    val hs = huellas(cm, k)
    val idx = indiceInvertido(hs)
    val cands = parejasCandidatas(idx)
    val ss = similitudes(hs, cands)
    val tH = medir(huellas(cm, k), corridas)
    val tHp = medir(huellasPar(cm, k), corridas)
    val tI = medir(indiceInvertido(hs), corridas)
    val tIp = medir(indiceInvertidoPar(hs), corridas)
    val tC = medir(parejasCandidatas(idx), corridas)
    val tS = medir(similitudes(hs, cands), corridas)
    val tSp = medir(similitudesPar(hs, cands, corte), corridas)
    val tR = medir(ranking(ss, umbral, p), corridas)
    val suma = tH + tI + tC + tS + tR
    println("| Etapa | Secuencial (ms) | Paralela (ms) | % del total secuencial |")
    println("|---|---|---|---|")
    println("| `huellas` | " + f2(tH) + " | " + f2(tHp) + " | " +
      f1(tH / suma * 100) + " |")
    println("| `indiceInvertido` | " + f2(tI) + " | " + f2(tIp) + " | " +
      f1(tI / suma * 100) + " |")
    println("| `parejasCandidatas` | " + f2(tC) + " | no se paraleliza | " +
      f1(tC / suma * 100) + " |")
    println("| `similitudes` | " + f2(tS) + " | " + f2(tSp) + " | " +
      f1(tS / suma * 100) + " |")
    println("| `ranking` | " + f2(tR) + " | no se paraleliza | " +
      f1(tR / suma * 100) + " |")
    println("| suma de etapas | " + f2(suma) + " | | 100.0 |")

    val total = medir(detectarConIndice(cm, k, umbral, p), corridas)
    val totalPar = medir(detectarConIndicePar(cm, k, umbral, p, corte), corridas)
    val fSec = (tC + tR) / suma
    val amdahl = 1.0 / (fSec + (1.0 - fSec) / nucleos)
    val observado = total / totalPar
    val fObs = (1.0 / observado - 1.0 / nucleos) / (1.0 - 1.0 / nucleos)

    println("\n## Ley de Amdahl, con P = " + nucleos + " núcleos\n")
    println("| Magnitud | Valor |")
    println("|---|---|")
    println("| `detectarConIndice` completo (ms) | " + f1(total) + " |")
    println("| `detectarConIndicePar` completo (ms) | " + f1(totalPar) + " |")
    println("| Speedup medido | " + f2(observado) + " |")
    println("| Fracción de etapas sin paralelizar (parejasCandidatas + ranking) | " +
      f3(fSec) + " |")
    println("| Speedup máximo por Amdahl con esa fracción | " + f2(amdahl) + " |")
    println("| Techo con P infinito, 1 / f | " + f2(1.0 / fSec) + " |")
    println("| Fracción secuencial implícita en el speedup medido | " +
      f3(fObs) + " |")
  }
}
