# Proceso

## Parte B: similitudes, índice invertido, candidatas, ranking y detectores

Este informe explica cómo se ejecutan las funciones de la parte B. Primero las
funciones de alto orden en las que se apoyan, con una traza sobre entradas
pequeñas, y después la única función recursiva de la parte, `construir`, que
vive dentro de `indiceInvertidoPar`, con su árbol de llamados y su pila.

Las funciones son: `similitudes`, `indiceInvertido`, `parejasCandidatas`,
`ranking`, `detectarDirecto` y `detectarConIndice` (en `Similitud.scala`), y
`indiceInvertidoPar`, `detectarDirectoPar` y `detectarConIndicePar` (en
`SimilitudPar.scala`).

Se usan estos tipos del proyecto:

```scala
type Fragmento = Vector[String]
type Huella    = Set[Fragmento]
type Indice    = Map[Fragmento, Set[Int]]
type Pareja    = (Int, Int)
type Medicion  = (Int, Int, Double)
```

---

## 1. Funciones de alto orden

Una función de alto orden es la que recibe otra función como argumento o la
devuelve. Ninguna de las funciones de esta parte tiene `var`, `while` ni
`return`: el "ciclo" lo hace siempre una función de alto orden de la colección.

| Función | Alto orden que usa | Función que recibe |
|---|---|---|
| `similitudes` | `map` | `{ case (i, j) => (i, j, jaccard(hs(i), hs(j))) }` |
| `indiceInvertido` | `zipWithIndex`, `foldLeft` (dos, anidados) | `(acc, (h, i)) => ...` y `(m, g) => m.updated(...)` |
| `parejasCandidatas` | `flatMap`, `for`-`yield`, `distinct`, `sorted` | `s => ...` por cada conjunto del índice |
| `ranking` | `filter`, `sortBy`, `take` | `m => m._3 >= umbral` y `m => (-m._3, m._1, m._2)` |
| `indiceInvertidoPar` | `slice`, `map` sobre un `Map`, `parallel`, y `foldLeft` dentro de `fusionar` | `{ case (g, docs) => (g, docs.map(_ + desde)) }` |
| `detectarDirecto`, `detectarConIndice` | composición de las anteriores | |
| `detectarDirectoPar`, `detectarConIndicePar` | composición, con `parallel` dentro de `huellasPar`, `indiceInvertidoPar` y `similitudesPar` | |

### 1.1 `similitudes`

```scala
def similitudes(hs: Vector[Huella], ps: Vector[Pareja]): Vector[Medicion] =
  ps.map { case (i, j) => (i, j, jaccard(hs(i), hs(j))) }
```

`map` aplica la función a cada pareja y arma un vector nuevo del mismo largo y
en el mismo orden. La función recibe una pareja `(i, j)`, busca las dos huellas
por posición y calcula su Jaccard. Con `hs = Vector(Set(a, b), Set(a), Set(c))`
y `ps = Vector((1, 2), (0, 1))`:

| Elemento de `ps` | Se calcula | Resultado |
|---|---|---|
| `(1, 2)` | `jaccard(Set(a), Set(c))` = 0/2 | `(1, 2, 0.0)` |
| `(0, 1)` | `jaccard(Set(a, b), Set(a))` = 1/2 | `(0, 1, 0.5)` |

### 1.2 `indiceInvertido`

```scala
def indiceInvertido(hs: Vector[Huella]): Indice =
  hs.zipWithIndex.foldLeft(Map[Fragmento, Set[Int]]()) {
    case (acc, (h, i)) =>
      h.foldLeft(acc)((m, g) => m.updated(g, m.getOrElse(g, Set[Int]()) + i))
  }
```

`zipWithIndex` pega a cada huella su posición: así `i` es el número del
documento sin necesidad de un contador que cambie. `foldLeft` recorre un
vector llevando un acumulado: el externo recorre los documentos y su acumulado
es el índice parcial; el interno recorre los fragmentos de un documento y
agrega el número del documento al conjunto de cada fragmento.

Traza con `hs = Vector(Set(ga), Set(ga, gb))`:

| Paso | Documento | Fragmento | Operación | Índice después |
|---|---|---|---|---|
| 0 | | | acumulado inicial | `Map()` |
| 1 | 0 | `ga` | `Set() + 0` | `Map(ga -> {0})` |
| 2 | 1 | `ga` | `{0} + 1` | `Map(ga -> {0, 1})` |
| 3 | 1 | `gb` | `Set() + 1` | `Map(ga -> {0, 1}, gb -> {1})` |

El orden en que un `Set` entrega sus fragmentos no importa: cada paso toca la
clave de un solo fragmento y agrega un número a un conjunto, y agregar a un
conjunto es una operación que da lo mismo en cualquier orden.

### 1.3 `parejasCandidatas` y la traducción del `for`

```scala
def parejasCandidatas(idx: Indice): Vector[Pareja] =
  idx.values.toVector.flatMap { s =>
    val v = s.toVector
    for {
      i <- v
      j <- v
      if i < j
    } yield (i, j)
  }.distinct.sorted
```

Por cada conjunto de documentos del índice (los que comparten un fragmento) se
generan todas las parejas `(i, j)` con `i < j`. `flatMap` junta las listas de
todos los fragmentos en una sola, `distinct` quita las parejas que salen por
más de un fragmento y `sorted` las deja en orden lexicográfico.

El `for` con `yield` no es una construcción nueva: el compilador lo traduce a
llamados de alto orden. El generador final se vuelve `map`, los anteriores
`flatMap`, y la guarda `if` se vuelve `withFilter`:

```scala
v.flatMap(i => v.withFilter(j => i < j).map(j => (i, j)))
```

Traza con `idx = Map(ga -> Set(0, 1), gb -> Set(0, 1), gc -> Set(1, 2))`:

| Fragmento | `s.toVector` | Parejas con `i < j` |
|---|---|---|
| `ga` | `(0, 1)` | `(0, 1)` |
| `gb` | `(0, 1)` | `(0, 1)` |
| `gc` | `(1, 2)` | `(1, 2)` |

`flatMap` las junta: `((0,1), (0,1), (1,2))`; `distinct` deja
`((0,1), (1,2))`; `sorted` ya las encuentra en orden.

### 1.4 `ranking`

```scala
def ranking(ss: Vector[Medicion], umbral: Double, p: Int): Vector[Medicion] =
  ss.filter(m => m._3 >= umbral)
    .sortBy(m => (-m._3, m._1, m._2))
    .take(p)
```

Es una tubería de tres pasos. `filter` se queda con las mediciones que llegan
al umbral. `sortBy` ordena por una clave de tres componentes: la similitud con
signo cambiado, para que mande la mayor primero, y después `i` y `j`, para que
un empate lo resuelvan los números de documento y el resultado no dependa del
orden de entrada. `take(p)` se queda con las primeras `p`.

Con `ms = ((0,1,0.4), (0,2,0.1), (1,2,0.9))`, `umbral = 0.4` y `p = 1`:

| Paso | Resultado |
|---|---|
| `filter` | `((0,1,0.4), (1,2,0.9))` |
| `sortBy` | `((1,2,0.9), (0,1,0.4))` |
| `take(1)` | `((1,2,0.9))` |

### 1.5 Los detectores

```scala
def detectarDirecto(c: Corpus, k: Int, umbral: Double, p: Int) = {
  val hs = huellas(c, k)
  ranking(similitudes(hs, parejas(c.length)), umbral, p)
}

def detectarConIndice(c: Corpus, k: Int, umbral: Double, p: Int) = {
  val hs = huellas(c, k)
  ranking(similitudes(hs, parejasCandidatas(indiceInvertido(hs))), umbral, p)
}
```

Son composición de funciones: la salida de cada etapa es la entrada de la
siguiente. La única diferencia es de dónde salen las parejas: todas las
posibles, o solo las candidatas del índice.

```mermaid
flowchart LR
    C["corpus c"] --> H["huellas"]
    C --> PD["parejas: todas, n por n-1 sobre 2"]
    H --> I["indiceInvertido"]
    I --> PC["parejasCandidatas"]
    PD --> S["similitudes"]
    PC --> S
    H --> S
    S --> R["ranking"]
    R --> O["Vector de Medicion"]
```

La rama `parejas` es la de `detectarDirecto`; la rama `indiceInvertido` y
`parejasCandidatas` es la de `detectarConIndice`.

### 1.6 Las versiones paralelas de los detectores

```scala
def detectarDirectoPar(c: Corpus, k: Int, umbral: Double, p: Int, corte: Int) = {
  val hs = huellasPar(c, k)
  ranking(similitudesPar(hs, parejas(c.length), corte), umbral, p)
}

def detectarConIndicePar(c: Corpus, k: Int, umbral: Double, p: Int, corte: Int) = {
  val hs = huellasPar(c, k)
  val idx = indiceInvertidoPar(hs)
  ranking(similitudesPar(hs, parejasCandidatas(idx), corte), umbral, p)
}
```

Tienen la misma forma que las secuenciales y cambian tres llamados por sus
versiones paralelas: `huellas` por `huellasPar`, `indiceInvertido` por
`indiceInvertidoPar` y `similitudes` por `similitudesPar`. Quedan secuenciales
`parejas`, `parejasCandidatas` y `ranking`.

---

## 2. La función recursiva: `construir` dentro de `indiceInvertidoPar`

```scala
def indiceInvertidoPar(hs: Vector[Huella]): Indice = {
  val base = 16

  def desplazar(idx: Indice, desde: Int): Indice =
    idx.map { case (g, docs) => (g, docs.map(_ + desde)) }

  def construir(desde: Int, hasta: Int): Indice =
    if (hasta - desde <= base)
      desplazar(indiceInvertido(hs.slice(desde, hasta)), desde)
    else {
      val medio = (desde + hasta) / 2
      val (iIzq, iDer) = parallel(construir(desde, medio),
        construir(medio, hasta))
      fusionar(iIzq, iDer)
    }

  construir(0, hs.length)
}
```

`construir(desde, hasta)` devuelve el índice de los documentos que ocupan las
posiciones `desde` hasta `hasta - 1` de `hs`, numerados con sus posiciones en
`hs`.

* **Caso base:** si el trozo tiene `base` documentos o menos, no vale la pena
  crear tareas. Se construye su índice con la función secuencial, que numera
  desde cero, y se le suma `desde` a cada número de documento.
* **Caso recursivo:** se parte el trozo por la mitad, las dos mitades se
  construyen en paralelo y los dos índices se fusionan.

### 2.1 Por qué hay que desplazar, y por qué en las hojas

`indiceInvertido(hs.slice(desde, hasta))` trabaja sobre un vector nuevo que
empieza en cero. El documento que en `hs` está en la posición `desde + j`
queda allí en la posición `j`. Si no se corrige, los números de documento de la
mitad derecha quedan corridos, y nada en los tipos lo advierte: sigue siendo un
`Map[Fragmento, Set[Int]]`.

Hay dos lugares donde se puede corregir. Una opción es desplazar cada vez que
se fusiona, sumando el largo de la mitad izquierda al índice derecho. La otra
es la que se implementó: desplazar una sola vez, en cada hoja, sumando `desde`.
Con la segunda, el desplazamiento ocurre dentro del trabajo que se reparte
entre tareas y `fusionar` no tiene que corregir nada. Con la primera, cada
nivel de fusión añadiría un recorrido completo del índice derecho, y ese
recorrido es secuencial.

### 2.2 Traza con base 1

Con `base = 16` y pocos documentos todo cae en el caso base, así que para ver
el desplazamiento se toma, solo en esta explicación, `base = 1` y
`hs = Vector(Set(g), Set(h), Set(g, h), Set(h))`:

| Llamado | Tipo | Índice local de `slice` | Después de `desplazar` |
|---|---|---|---|
| `construir(0, 1)` | hoja | `g -> {0}` | `g -> {0}` |
| `construir(1, 2)` | hoja | `h -> {0}` | `h -> {1}` |
| `construir(2, 3)` | hoja | `g -> {0}, h -> {0}` | `g -> {2}, h -> {2}` |
| `construir(3, 4)` | hoja | `h -> {0}` | `h -> {3}` |

Después se fusiona, de las hojas hacia arriba:

| Llamado | Fusión | Resultado |
|---|---|---|
| `construir(0, 2)` | `{g->{0}}` con `{h->{1}}` | `g -> {0}, h -> {1}` |
| `construir(2, 4)` | `{g->{2}, h->{2}}` con `{h->{3}}` | `g -> {2}, h -> {2, 3}` |
| `construir(0, 4)` | las dos anteriores | `g -> {0, 2}, h -> {1, 2, 3}` |

Es lo que da `indiceInvertido(hs)`: `g` está en los documentos 0 y 2, y `h` en
1, 2 y 3. Si no se hubiera desplazado en las hojas, `construir(2, 3)` habría
dejado `g -> {0}` y el resultado final habría dicho que `g` está en `{0}` en
lugar de `{0, 2}`.

### 2.3 Árbol de llamados

Para `hs` de 40 huellas y `base = 16`:

```mermaid
flowchart TD
    A["construir(0, 40): 40 mayor que 16, se parte"] --> B["construir(0, 20): 20 mayor que 16, se parte"]
    A --> C["construir(20, 40): 20 mayor que 16, se parte"]
    B --> D["construir(0, 10): hoja"]
    B --> E["construir(10, 20): hoja"]
    C --> F["construir(20, 30): hoja"]
    C --> G["construir(30, 40): hoja"]
```

Las cuatro hojas se pueden calcular a la vez. Al volver, cada nodo interior
hace un `fusionar` de los resultados de sus dos hijos, y el nodo raíz entrega
el índice completo.

### 2.4 Cómo trabaja `parallel` en un nodo

`parallel(a, b)` del paquete `common` crea una tarea para `b`, calcula `a` en
el mismo hilo que llamó, y espera la tarea de `b` con `join`.

```mermaid
sequenceDiagram
    participant P as hilo que llama
    participant Q as ForkJoinPool
    P->>Q: task con construir(20, 40)
    Note over P,Q: las dos mitades avanzan a la vez
    P->>P: construir(0, 20)
    Q->>Q: construir(20, 40) en otro hilo
    P->>Q: join
    Q-->>P: índice de los documentos 20 a 39
    P->>P: fusionar(iIzq, iDer)
```

### 2.5 La pila de llamadas

La pila es de cada hilo. En el hilo que ejecuta la rama izquierda de todo, en
el momento más profundo, los marcos son:

```text
(tope)
indiceInvertido(hs.slice(0, 10))        hoja: la secuencial
construir(0, 10)                        base: 10 <= 16
parallel(...)                           reparte el trabajo de construir(0, 20)
construir(0, 20)
parallel(...)                           reparte el trabajo de construir(0, 40)
construir(0, 40)
indiceInvertidoPar(hs)
detectarConIndicePar(...)
(fondo)
```

La rama derecha, `construir(20, 40)`, corre en la pila de otro hilo del
`ForkJoinPool`, o en la del mismo hilo si este termina antes su rama izquierda
y toma la tarea al hacer `join`.

Dos propiedades de esta pila:

* **No es recursión de cola.** Tras el llamado recursivo todavía hay trabajo
  pendiente: `fusionar`. Por eso `@tailrec` no se podría aplicar, a diferencia
  del `loop` del factorial del ejemplo del curso.
* **No hay riesgo de desbordar la pila.** Cada nivel parte el rango por la
  mitad, así que la profundidad es de $\lceil \log_2 (n / \text{base}) \rceil + 1$
  marcos de `construir`, no de $n$. Para $n = 40$ y base 16 son 3 marcos, y
  para $n = 400$ serían 6.

`construir` termina porque `hasta - desde` baja en cada llamado recursivo: si
`hasta - desde > base >= 1` entonces `hasta - desde >= 2`, y `medio` queda
estrictamente entre `desde` y `hasta`, así que los dos rangos nuevos son más
pequeños que el original. Con un rango de 16 o menos se llega al caso base.
