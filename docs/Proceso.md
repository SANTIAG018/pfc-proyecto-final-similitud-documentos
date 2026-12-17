# Proceso
## Parte A: `normalizar`, `fragmentos`, `huella`, `huellas`, `jaccard`, `parejas`, `huellasPar`, `similitudesPar` y `fusionar`

De estas nueve funciones, dos son recursivas: `fragmentos` (recursión lineal) y `similitudesPar` (recursión en árbol, dividiendo a la mitad). Las otras siete no se llaman a sí mismas. Cinco de ellas se apoyan en funciones de alto orden, que son las que reciben otra función como argumento (`map`, `filter`, `flatMap`, `foldLeft`), o en `parallel`, que recibe sus dos trabajos como argumentos por nombre (`=> A`, `=> B`). Las otras dos, `huella` y `jaccard`, usan operaciones de conjuntos (`toSet`, `intersect`, `size`) que no reciben ninguna función, y por eso no se cuentan como de alto orden.

La Parte B, con `similitudes`, `indiceInvertido`, `parejasCandidatas`, `ranking` y las soluciones completas, está más abajo en este mismo informe.

---

### A.1 `fragmentos`: recursión lineal

```scala
def fragmentos(ts: Vector[String], k: Int): Vector[Fragmento] = {
  if (ts.length < k) Vector()
  else ts.take(k) +: fragmentos(ts.tail, k)
}
```

Casos:

- Caso base: si el vector tiene menos de `k` palabras, ya no cabe ningún fragmento y devuelve el vector vacío.
- Caso recursivo: la primera ventana son las `k` primeras palabras (`ts.take(k)`). Esa ventana se pone al frente de los fragmentos del resto (`ts.tail`), que tiene una palabra menos.

Cada llamado hace una sola llamada recursiva, por eso es lineal. No es recursión de cola: cuando vuelve la llamada todavía falta hacer `+:`, así que cada llamado tiene que quedarse esperando en la pila. Se escogió así porque la función queda igual a la definición matemática (primer fragmento más fragmentos del resto) y la prueba de corrección sale directa por inducción. El precio es que la pila crece con el tamaño del documento.

#### Ejemplo pequeño: `fragmentos(Vector("el", "gato", "duerme", "en"), 3)`

Llamo `F0`, `F1` y `F2` a los tres llamados que se crean:

- `F0` = `fragmentos(Vector(el, gato, duerme, en), 3)`
- `F1` = `fragmentos(Vector(gato, duerme, en), 3)`
- `F2` = `fragmentos(Vector(duerme, en), 3)`

La pila, paso a paso (la cima es lo primero que aparece):

| Paso | Qué pasa | Pila (cima primero) |
|---|---|---|
| 1 | Se llama `F0`. Tiene 4 palabras, 4 no es menor que 3. Queda pendiente `Vector(el, gato, duerme) +: ?` | `F0` |
| 2 | `F0` llama a `F1` con `ts.tail`. Tiene 3 palabras, no es el caso base. Queda pendiente `Vector(gato, duerme, en) +: ?` | `F1`, `F0` |
| 3 | `F1` llama a `F2`. Tiene 2 palabras, 2 es menor que 3: caso base. | `F2`, `F1`, `F0` |
| 4 | `F2` devuelve `Vector()` y sale de la pila. | `F1`, `F0` |
| 5 | `F1` completa su pendiente: `Vector(gato, duerme, en) +: Vector()` da `Vector(Vector(gato, duerme, en))`. Devuelve y sale. | `F0` |
| 6 | `F0` completa su pendiente: `Vector(el, gato, duerme) +: Vector(Vector(gato, duerme, en))`. Devuelve y sale. | vacía |

Resultado: `Vector(Vector(el, gato, duerme), Vector(gato, duerme, en))`. Son los dos fragmentos que se esperan: `t - k + 1 = 4 - 3 + 1 = 2`.

```mermaid
sequenceDiagram
    participant F0 as F0 fragmentos de el gato duerme en
    participant F1 as F1 fragmentos de gato duerme en
    participant F2 as F2 fragmentos de duerme en
    F0->>F1: llama con ts.tail, k = 3
    F1->>F2: llama con ts.tail, k = 3
    Note over F2: 2 es menor que 3, caso base
    F2-->>F1: Vector()
    Note over F1: Vector(gato, duerme, en) +: Vector()
    F1-->>F0: Vector(Vector(gato, duerme, en))
    Note over F0: Vector(el, gato, duerme) +: lo que llegó
```

#### Ejemplo del enunciado: `d0` con `k = 3`

`d0` = "el gato duerme en el sofa" tiene 6 palabras, así que se esperan 4 fragmentos y la pila llega a 5 llamados (4 recursivos más el caso base).

| Llamado | Palabras que quedan | ¿Caso base? | Primera ventana | Devuelve al terminar |
|---|---|---|---|---|
| 0 | el gato duerme en el sofa (6) | no | el gato duerme | los 4 fragmentos |
| 1 | gato duerme en el sofa (5) | no | gato duerme en | los últimos 3 |
| 2 | duerme en el sofa (4) | no | duerme en el | los últimos 2 |
| 3 | en el sofa (3) | no | en el sofa | solo el último |
| 4 | el sofa (2) | sí | no hay | `Vector()` |

Los llamados se abren del 0 al 4 y se cierran del 4 al 0. Cada uno agrega su ventana al frente del resultado que le devuelve el siguiente.

#### Casos de borde

- Menos de `k` palabras: hay un solo llamado, que cae en el caso base y devuelve `Vector()`.
- Exactamente `k` palabras: hay dos llamados. El primero devuelve su única ventana y el segundo (con `k - 1` palabras) es el caso base.
- En total, para un documento de `t` palabras con `t >= k`, la pila llega a `t - k + 2` llamados.
- `k` tiene que ser al menos 1, como pide el enunciado. Con `k = 0` el caso base nunca se cumple mientras queden palabras, y al llegar al vector vacío `ts.tail` lanza una excepción: `fragmentos(Vector("a", "b"), 0)` termina con `UnsupportedOperationException: empty.tail`. No está entre las pruebas del repositorio porque el enunciado fija `k >= 1`.

---

### A.2 `similitudesPar`: recursión en árbol con `parallel`

```scala
def similitudesPar(hs: Vector[Huella], ps: Vector[Pareja],
                   corte: Int): Vector[Medicion] = {
  if (ps.length < corte || ps.length < 2) similitudes(hs, ps)
  else {
    val (izq, der) = ps.splitAt(ps.length / 2)
    val (mIzq, mDer) = parallel(
      similitudesPar(hs, izq, corte),
      similitudesPar(hs, der, corte))
    mIzq ++ mDer
  }
}
```

Casos:

- Caso base: si quedan menos de `corte` parejas, se comparan de forma secuencial con `similitudes`. Lo mismo si queda una pareja o ninguna (`ps.length < 2`): no hay nada que partir. Más abajo explico por qué esa segunda condición es necesaria.
- Caso recursivo: se parte el vector en dos mitades. Las dos mitades se resuelven en paralelo con `parallel`, y los resultados se pegan en el mismo orden con `++`.

Cada llamado hace dos llamadas recursivas, por eso es recursión en árbol y no lineal.

#### Cómo funciona `parallel` por dentro

Del paquete `common` (el de clase):

```scala
def parallel[A, B](taskA: => A, taskB: => B): (A, B) = {
  val right = task { taskB }
  val left = taskA
  (left, right.join())
}
```

El trabajo de la derecha (`taskB`) se manda al pool de tareas con `task`. El de la izquierda (`taskA`) lo hace el mismo hilo que llamó. Después ese hilo espera con `join()` a que termine la derecha. Por eso, en la pila del hilo que llamó, solo se ve bajar la rama izquierda. La derecha tiene su propia pila, en el hilo del pool que la tome, y no se puede saber de antemano cuál será.

#### Ejemplo: Ejemplo 2 del enunciado, `k = 3`, `corte = 3`

Con 4 documentos hay `4 * 3 / 2 = 6` parejas:

`ps = Vector((0,1), (0,2), (0,3), (1,2), (1,3), (2,3))`

El árbol de llamados:

```mermaid
flowchart TD
    A["A: 6 parejas, se parte"] --> B["B: 3 parejas, se parte"]
    A --> C["C: 3 parejas, se parte"]
    B --> B1["B1: 1 pareja, caso base"]
    B --> B2["B2: 2 parejas, caso base"]
    C --> C1["C1: 1 pareja, caso base"]
    C --> C2["C2: 2 parejas, caso base"]
```

Por qué queda así: `A` tiene 6 parejas, 6 no es menor que 3, y se parte en 3 y 3. `B` y `C` tienen 3, y 3 tampoco es menor que 3, así que también se parten (`splitAt(3 / 2)` deja 1 a la izquierda y 2 a la derecha). Los vectores de 1 y de 2 parejas sí son menores que 3 y son casos base. En total hay 7 llamados y 4 hojas.

Una ejecución posible, mirando la pila del hilo principal (cima primero):

| Paso | Qué pasa | Pila del hilo principal |
|---|---|---|
| 1 | Se llama `A`. Se parte en `B` y `C`. | `A` |
| 2 | `A` manda `C` al pool y sigue con `B`. `B` se parte en `B1` y `B2`. | `B`, `A` |
| 3 | `B` manda `B2` al pool y sigue con `B1`. | `B1`, `B`, `A` |
| 4 | `B1` es caso base: calcula `similitudes` de `(0,1)` y devuelve `Vector((0,1,0.75))`. | `B`, `A` |
| 5 | `B` espera con `join` a `B2`, que es caso base y devuelve `Vector((0,2,0.0), (0,3,0.0))`. Si ningún otro hilo la había tomado, la ejecuta el mismo hilo principal al hacer `join`. | `B`, `A` |
| 6 | `B` pega `B1 ++ B2` y devuelve. | `A` |
| 7 | `A` espera con `join` a `C`. `C` hace lo mismo que `B`: se parte en `C1` y `C2`, y devuelve `Vector((1,2,0.0), (1,3,0.0), (2,3,0.5))`. | `A` |
| 8 | `A` pega `B ++ C` y devuelve. | vacía |

```mermaid
sequenceDiagram
    participant H as Hilo principal
    participant P as Pool de tareas
    Note over H: A, 6 parejas, se parte
    H->>P: manda la tarea C, 3 parejas
    Note over H: sigue con B, 3 parejas, se parte
    H->>P: manda la tarea B2, 2 parejas
    Note over H: sigue con B1, caso base
    H->>H: B1 devuelve Vector((0,1,0.75))
    P-->>H: B2 devuelve Vector((0,2,0.0), (0,3,0.0))
    Note over H: B pega B1 y B2
    P-->>H: C devuelve Vector((1,2,0.0), (1,3,0.0), (2,3,0.5))
    Note over H: A pega B y C
```

El orden en que terminan las tareas puede cambiar de una corrida a otra, pero el resultado no: siempre es `mIzq ++ mDer`, en ese orden. El resultado final es:

`Vector((0,1,0.75), (0,2,0.0), (0,3,0.0), (1,2,0.0), (1,3,0.0), (2,3,0.5))`

Es el mismo que da `similitudes(hs, ps)`, como lo comprueba la prueba de `SimilitudParTest` que compara las dos sobre el Ejemplo 2, y coincide con los valores 0,75 y 0,5 del enunciado.

#### Por qué hace falta `ps.length < 2`

Si solo estuviera `ps.length < corte`, con `corte <= 1` un vector de 1 pareja no sería caso base. Se partiría con `splitAt(0)`, que deja `(Vector(), ps)`: la mitad derecha es igual al vector original y la función se llamaría para siempre. Lo mismo pasa con el vector vacío. Con `ps.length < 2` los vectores de 0 y 1 parejas siempre terminan, y en los demás, las dos mitades son estrictamente más chicas. Las pruebas `corte cero termina` y `corte uno` revisan justo esto.

#### Qué controla `corte`

Las hojas del árbol tienen entre `corte / 2` y `corte - 1` parejas, aproximadamente, así que el número de tareas es del orden de `n(n-1)/2 / corte`. Un corte chico crea muchas tareas, y un corte grande crea pocas. La profundidad del árbol es de unos `log2` de (parejas / corte), así que la pila de cada hilo es corta, no como en `fragmentos`.

---

### A.3 Funciones de alto orden en el resto de la parte

La tabla dice qué función de alto orden usa cada una y qué hace ahí. Una función es de alto orden si recibe otra función como argumento; `toSet`, `intersect` y `splitAt` no la reciben, así que se anotan aparte.

| Función | Funciones de alto orden | Qué hacen en este caso |
|---|---|---|
| `normalizar` | `map`, `filter` | `map` cambia cada carácter que no es letra ni dígito por un espacio. `filter` quita las cadenas vacías que deja `split`. |
| `huella` | ninguna | No recibe funciones. `fragmentos(...).toSet` pasa el vector de fragmentos a un conjunto, y los repetidos desaparecen. |
| `huellas` | `map` | Aplica `huella` a cada documento del corpus, en el mismo orden. |
| `jaccard` | ninguna | No recibe funciones. `intersect` calcula los fragmentos que tienen en común las dos huellas, y `size` los cuenta. |
| `parejas` | `flatMap`, `map` (con `for`/`yield`) | El `for` con `yield` el compilador lo traduce a `flatMap` y `map`. |
| `huellasPar` | `parallel` (argumentos por nombre) y, dentro de `huellas`, `map` | `splitAt` parte el corpus en dos mitades, y `parallel` calcula las huellas de cada una a la vez. |
| `fusionar` | `foldLeft` | Recorre el segundo índice y va agregando sus entradas al primero. |

#### `normalizar`

```scala
texto.toLowerCase
  .map(c => if (c.isLetterOrDigit) c else ' ')
  .split("\\s+")
  .filter(_.nonEmpty)
  .toVector
```

Con la entrada `"Sala 302, piso 3"`:

| Paso | Resultado |
|---|---|
| `toLowerCase` | `"sala 302, piso 3"` |
| `map` (lo que no es letra ni dígito pasa a espacio) | `"sala 302  piso 3"` |
| `split("\\s+")` (parte por rachas de espacios) | `Array("sala", "302", "piso", "3")` |
| `filter(_.nonEmpty)` | igual, no había vacías |
| `toVector` | `Vector("sala", "302", "piso", "3")` |

El `filter` sirve cuando el texto empieza con un separador. Con `"  hola"`, `split` deja una cadena vacía al principio (`Array("", "hola")`) y `filter` la quita. Con el texto vacío, `split` devuelve `Array("")` y el resultado final es `Vector()`.

#### `parejas`

```scala
for {
  i <- Vector.range(0, n)
  j <- Vector.range(i + 1, n)
} yield (i, j)
```

El compilador lo traduce a:

```scala
Vector.range(0, n).flatMap(i => Vector.range(i + 1, n).map(j => (i, j)))
```

Con `n = 3`:

| `i` | `Vector.range(i + 1, 3)` | Parejas que aporta |
|---|---|---|
| 0 | `Vector(1, 2)` | `(0,1)`, `(0,2)` |
| 1 | `Vector(2)` | `(1,2)` |
| 2 | `Vector()` | ninguna |

`flatMap` junta los tres resultados en uno solo: `Vector((0,1), (0,2), (1,2))`.

#### `huellasPar`

```scala
val (izq, der) = c.splitAt(c.length / 2)
val (hIzq, hDer) = parallel(huellas(izq, k), huellas(der, k))
hIzq ++ hDer
```

Con un corpus de 3 documentos, `splitAt(1)` deja 1 documento a la izquierda y 2 a la derecha. Un hilo calcula las huellas de uno y otro las de los dos, y al final se pegan con `++`. Con 0 o 1 documentos, la mitad izquierda queda vacía y todo el trabajo se hace en la derecha; funciona igual, solo que sin ganancia.

No hay recursión: se parte una sola vez. Eso tiene una consecuencia que se analiza en `Paralelizacion.md`: como mucho hay 2 trozos de trabajo en paralelo, sin importar cuántos núcleos tenga la máquina.

#### `fusionar`

```scala
i2.foldLeft(i1) {
  case (acc, (g, docs)) =>
    acc.updated(g, acc.getOrElse(g, Set[Int]()) ++ docs)
}
```

`foldLeft` empieza con `i1` y va tomando las entradas de `i2` una por una. Con `i1 = Map(A -> Set(0), B -> Set(0,1))` e `i2 = Map(B -> Set(2), C -> Set(3))` (donde `A`, `B` y `C` son fragmentos):

| Paso | Entrada de `i2` | Qué se hace | `acc` después |
|---|---|---|---|
| inicio | | `acc = i1` | `A -> {0}`, `B -> {0,1}` |
| 1 | `B -> {2}` | `B` ya está: se une `{0,1} ++ {2}` | `A -> {0}`, `B -> {0,1,2}` |
| 2 | `C -> {3}` | `C` no está: se une `{} ++ {3}` | `A -> {0}`, `B -> {0,1,2}`, `C -> {3}` |

La clave está en `getOrElse(g, Set())`: si el fragmento no estaba en `acc` se parte de un conjunto vacío, y si estaba se parte de lo que ya tenía. En los dos casos el conjunto final es la unión.

`fusionar` no corrige posiciones. Quien la use con dos mitades de un corpus tiene que desplazar antes los números de documento de la mitad derecha.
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

### 2.6 La pila paso a paso

Con la misma traza de la sección 2.2 (`base = 1`, solo para la explicación, y
4 huellas). Se muestra la pila del hilo principal (cima primero) en una
ejecución en la que las ramas derechas las toman otros hilos:

| Paso | Qué pasa | Pila del hilo principal |
|---|---|---|
| 1 | Se llama `construir(0, 4)`. Se parte; `construir(2, 4)` va al pool. | `construir(0,4)` |
| 2 | Llama a `construir(0, 2)`. Se parte; `construir(1, 2)` va al pool. | `construir(0,2)`, `construir(0,4)` |
| 3 | Llama a `construir(0, 1)`: caso base. | `construir(0,1)`, `construir(0,2)`, `construir(0,4)` |
| 4 | `construir(0, 1)` devuelve `g -> {0}` y sale. | `construir(0,2)`, `construir(0,4)` |
| 5 | `join` de `construir(1, 2)`, que devuelve `h -> {1}`. Se fusiona y sale. | `construir(0,4)` |
| 6 | `join` de `construir(2, 4)`, que en su hilo devuelve `g -> {2}, h -> {2, 3}`. | `construir(0,4)` |
| 7 | Se fusionan las dos mitades: `g -> {0, 2}, h -> {1, 2, 3}`. Devuelve y sale. | vacía |
