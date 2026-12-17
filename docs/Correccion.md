# Corrección
## Parte A: `normalizar`, `fragmentos`, `huella`, `huellas`, `jaccard`, `parejas`, `huellasPar`, `similitudesPar` y `fusionar`

Este informe argumenta que cada función de la parte A hace lo que el enunciado pide. Donde hay recursión (`fragmentos` y `similitudesPar`) se demuestra por inducción; en las demás se razona directamente sobre lo que hace cada operación. Al final están la propiedad $|H_k(d)| \le t - k + 1$, la demostración de que $J$ está entre $0$ y $1$ (hecho (J1) que usa la parte B) y la especificación de `fusionar` que usa la parte B, y la lista de pruebas.

### A.0 Notación

Un documento es $d = \langle id, ts \rangle$ con $ts = \langle w_0, \ldots, w_{t-1} \rangle$, $t = |ts|$, y se fija $k \ge 1$. El fragmento que empieza en $i$ es $g_i = \langle w_i, \ldots, w_{i+k-1} \rangle$. La sucesión de fragmentos es:

```math
\operatorname{frag}_k(ts) =
\begin{cases}
\langle g_0, g_1, \ldots, g_{t-k} \rangle & \text{si } t \ge k \\
\langle\ \rangle & \text{si } t < k
\end{cases}
```

Su longitud es $`\max(0,\, t - k + 1)`$. La huella es el conjunto de sus elementos, $`H_k(d) = \{ g_i \mid 0 \le i \le t-k \}`$.

### A.1 `normalizar`

**Especificación.** Dado un texto $x$, el resultado es la sucesión, en el orden en que aparecen, de las rachas maximales de letras y dígitos de $x$ pasado a minúsculas. Cada palabra es no vacía y solo tiene letras y dígitos.

**Argumento, etapa por etapa.**

1. `toLowerCase` deja cada letra en minúscula y no cambia cuáles caracteres son letras o dígitos.
2. `map(c => if (c.isLetterOrDigit) c else ' ')` conserva las posiciones. Después de este paso todo carácter es una letra, un dígito o un espacio, y los espacios son exactamente los que antes eran signos o separadores. Las rachas maximales de letras y dígitos no cambian.
3. `split("\\s+")` parte el texto en las rachas de espacios en blanco. Como el único blanco que queda es el espacio que se insertó (ni las letras ni los dígitos son blancos), los trozos son exactamente las rachas maximales de letras y dígitos, en orden. Si el texto empieza con un separador, `split` deja una cadena vacía al principio, y si el texto es vacío devuelve `Array("")`.
4. `filter(_.nonEmpty)` quita esas cadenas vacías, sin tocar las demás ni su orden.

Por lo tanto el resultado cumple la especificación. Con un texto sin letras ni dígitos todos los trozos son vacíos o no hay ninguno, y el resultado es `Vector()`. La función no es recursiva, así que termina.

### A.2 `fragmentos`

**Teorema.** Para todo vector $ts$ de longitud $t$ y todo $k \ge 1$, `fragmentos(ts, k)` $= \operatorname{frag}_k(ts)$.

**Demostración** por inducción fuerte sobre $t$.

*Caso base, $t < k$.* El programa devuelve `Vector()`, que es $\operatorname{frag}_k(ts)$ cuando $t < k$.

*Paso, $t \ge k$.* Como $k \ge 1$, $ts$ no es vacío y `ts.tail` existe, con longitud $t - 1 < t$. El programa devuelve `ts.take(k) +: fragmentos(ts.tail, k)`. Por hipótesis de inducción, `fragmentos(ts.tail, k)` es $\operatorname{frag}_k(ts.tail)$. Los fragmentos de `ts.tail` que empiezan en $i = 0, \ldots, t-1-k$ son $\langle w_{i+1}, \ldots, w_{i+k} \rangle = g_{i+1}$, o sea los fragmentos de $ts$ que empiezan en $1, \ldots, t-k$. Si $t = k$ no hay ninguno, porque $t - 1 < k$, y solo queda $g_0$. Como `ts.take(k)` $= \langle w_0, \ldots, w_{k-1} \rangle = g_0$, al ponerlo al frente queda $\langle g_0, g_1, \ldots, g_{t-k} \rangle$. $\blacksquare$

**Cantidad.** La longitud del resultado es $\max(0, t - k + 1)$: cada llamado con $t \ge k$ agrega un fragmento y la longitud de $ts$ baja en uno hasta llegar a $k - 1$.

**Terminación.** La medida $|ts|$ baja en uno en cada llamado recursivo y el caso base se alcanza cuando $|ts| < k$. La hipótesis $k \ge 1$ es necesaria: con $k = 0$ el caso base nunca se cumple mientras haya palabras, y al llegar al vector vacío `ts.tail` lanza `UnsupportedOperationException: empty.tail`.

### A.3 `huella` y la cota de su tamaño

`huella(d, k)` es `fragmentos(d._2, k).toSet`. Por A.2, `fragmentos` devuelve $\langle g_0, \ldots, g_{t-k} \rangle$, y `toSet` devuelve el conjunto de los elementos de una sucesión. Es decir $`\{ g_i \mid 0 \le i \le t-k \} = H_k(d)`$, que es lo que pide el enunciado.

**Propiedad.** Para $t \ge k$, $|H_k(d)| \le t - k + 1$, con igualdad si y solo si el documento no repite ningún fragmento. Para $t < k$, $H_k(d) = \emptyset$.

**Demostración.** Sea $`\varphi : \{0, \ldots, t-k\} \to H_k(d)`$ dada por $\varphi(i) = g_i$. Es sobreyectiva por definición de $H_k(d)$. Una función sobreyectiva entre conjuntos finitos no puede aumentar la cantidad de elementos, así que $`|H_k(d)| \le |\{0, \ldots, t-k\}| = t - k + 1`$. Además, una sobreyección entre conjuntos finitos es biyección si y solo si es inyectiva, y entonces los dos conjuntos tienen el mismo tamaño. Que $\varphi$ sea inyectiva significa que $g_i \ne g_j$ siempre que $i \ne j$, o sea que ningún fragmento se repite. Luego $|H_k(d)| = t - k + 1$ si y solo si no hay fragmentos repetidos. $\blacksquare$

Por ejemplo, el documento `a a a a` con $k = 2$ tiene $t - k + 1 = 3$ fragmentos y todos son `(a, a)`, así que $|H| = 1 < 3$. El documento `a b c d e` con $k = 2$ no repite ninguno y $|H| = 4 = 5 - 2 + 1$.

### A.4 `huellas`

`huellas(c, k)` es `c.map(d => huella(d, k))`. Por la definición de `map`, el resultado tiene la longitud de $c$ y, en la posición $i$, la huella $H_k(d_i)$, en el mismo orden del corpus. Es la especificación del enunciado y no hay recursión propia.

### A.5 `jaccard`

Con `inter` $= |A \cap B|$ y `union` $= |A| + |B| - |A \cap B|$, el principio de inclusión y exclusión da `union` $= |A \cup B|$. El programa devuelve $0.0$ si `union` $= 0$ y `inter.toDouble / union` en otro caso, que es la definición de $J$ (el `toDouble` evita la división entera).

**(J1) $0 \le J(A,B) \le 1$.** Si $|A \cup B| = 0$, $J = 0$. Si no, $A \cap B \subseteq A \cup B$ da $0 \le |A \cap B| \le |A \cup B|$, y al dividir por $|A \cup B| > 0$ queda $0 \le J \le 1$.

**Otras propiedades que se prueban igual de directo:**

* **Simetría.** $J(A, B) = J(B, A)$, porque $A \cap B = B \cap A$ y $|A| + |B|$ no depende del orden.
* **Iguales.** Si $A = B \ne \emptyset$, $|A \cap B| = |A \cup B| = |A|$ y $J = 1$.
* **Vacías.** $J(\emptyset, \emptyset) = 0$ por la rama `union == 0`. Si solo una es vacía, la intersección es vacía y la unión no, así que $J = 0$.

El hecho (J2), $J > 0 \iff A \cap B \ne \emptyset$, se demuestra en el informe de la parte B.

### A.6 `parejas`

El `for` con `yield` se traduce a `Vector.range(0, n).flatMap(i => Vector.range(i + 1, n).map(j => (i, j)))`. Sea $`P_n = \{ (i, j) \mid 0 \le i < j < n \}`$.

* **Solo hay elementos de $P_n$.** Se genera $`i \in \{0, \ldots, n-1\}`$ y, para cada $i$, $`j \in \{i+1, \ldots, n-1\}`$, así que $0 \le i < j < n$.
* **Están todos.** Si $(i, j) \in P_n$, entonces $`i \in \{0, \ldots, n-1\}`$ porque $i < j < n$, y $`j \in \{i+1, \ldots, n-1\}`$, así que se genera.
* **Sin repetidos.** Un par $(i, j)$ solo sale del valor de $i$ que lo contiene y del valor de $j$ que lo contiene.
* **Cantidad.**

```math
|P_n| = \sum_{i=0}^{n-1} (n - 1 - i) = \frac{n(n-1)}{2} = \binom{n}{2}.
```

* **Orden.** Los pares salen en orden lexicográfico. Con $n = 0$ o $n = 1$ los rangos son vacíos y el resultado es `Vector()`.

### A.7 `huellasPar`

**Teorema.** `huellasPar(c, k) == huellas(c, k)` para todo corpus $c$.

**Demostración.** Sea $m = \lfloor n / 2 \rfloor$ y `(izq, der) = c.splitAt(m)`. Por la definición de `splitAt`, $`c = izq \mathbin{+\!\!+} der`$. Como `huellas` es un `map`, y `map` distribuye sobre la concatenación, `huellas(c, k)` $=$ `huellas(izq, k)` $`\mathbin{+\!\!+}`$ `huellas(der, k)`. `parallel(a, b)` devuelve el par (valor de `a`, valor de `b`), y los dos trabajos solo leen datos inmutables y no escriben en ningún estado compartido, por lo que el valor no depende de cómo se reparta el trabajo entre hilos. Entonces `hIzq ++ hDer` es la huella de cada documento, en el orden de $c$. $\blacksquare$

No hay recursión, así que termina. Con $n = 0$ o $n = 1$, `izq` queda vacío y todo el trabajo se hace en `der`; el resultado es igual, aunque sin ganancia.

### A.8 `similitudesPar`

**Teorema.** Para todo `hs`, toda `ps` y todo `corte`, `similitudesPar(hs, ps, corte) == similitudes(hs, ps)`, incluido el orden.

**Demostración** por inducción fuerte sobre $n = |ps|$. Se usa que `similitudes(hs, ps)` es `ps.map(f)` con $f$ pura (calcula el Jaccard de las dos huellas de la pareja), y que `map` distribuye sobre `++`.

*Caso base, `ps.length < corte` o $n < 2$.* El programa llama directamente a `similitudes(hs, ps)`.

*Paso, $n \ge 2$ y $n \ge$ `corte`.* Sea $m = \lfloor n/2 \rfloor$. Como $n \ge 2$, $1 \le m < n$, y entonces las dos mitades `izq` (longitud $m$) y `der` (longitud $n - m$) cumplen $1 \le m < n$ y $1 \le n - m < n$: las dos son estrictamente más cortas que $ps$. Por hipótesis de inducción, cada llamado recursivo devuelve `similitudes` de su mitad. Como `parallel` devuelve los valores de los dos trabajos, sin que importe quién los calcule, el resultado es `similitudes(hs, izq) ++ similitudes(hs, der)` $=$ `(izq ++ der).map(f)` $=$ `ps.map(f)`. $\blacksquare$

**Terminación.** En cada llamado recursivo la longitud baja estrictamente, y con longitud $0$ o $1$ se cae siempre en el caso base. La condición `ps.length < 2` es indispensable cuando `corte` $\le 1$: sin ella, un vector de una pareja se partiría con `splitAt(0)` en `(Vector(), ps)`, y el llamado derecho recibiría el mismo vector, sin fin. Con ella, las pruebas `corte cero termina` y `corte uno` pasan. El valor de `corte` cambia cuánto trabajo se reparte, pero nunca el resultado.

### A.9 `fusionar`

**Especificación.** Para todo fragmento $g$, `fusionar(i1, i2)(g)` $= I_1(g) \cup I_2(g)$, donde un fragmento que no está en un índice se toma con el conjunto vacío. Esta es la especificación que usa la parte B (en la sección 8, `indiceInvertidoPar`).

**Demostración.** `fusionar` es `i2.foldLeft(i1)(...)`. Sea $S$ un subconjunto de las entradas de `i2` ya procesadas. **Invariante:** para todo $g$, `acc(g)` $= I_1(g) \cup (I_2(g)$ si $g \in S$, y $\emptyset$ si no$)$.

* *Inicio.* $S = \emptyset$ y `acc` $= I_1$, así que se cumple.
* *Paso.* Se procesa la entrada $(g_0, docs)$. El programa hace `acc.updated(g0, acc.getOrElse(g0, Set()) ++ docs)`: para $g_0$ el nuevo valor es `acc(g0)` $\cup\ docs$, y como las llaves de un `Map` no se repiten, $docs = I_2(g_0)$; para los demás $g$ nada cambia. El invariante se mantiene con $`S \cup \{g_0\}`$.
* *Final.* Al procesar todas las entradas, `acc(g)` $= I_1(g) \cup I_2(g)$ para todo $g$ de `i2`, y los $g$ que solo están en `i1` quedan intactos. $\blacksquare$

Como la unión es conmutativa y asociativa, el orden en que `foldLeft` recorre las entradas de `i2` no importa. `fusionar` no corrige posiciones: quien la use con dos mitades de un corpus debe desplazar antes los números de documento de la mitad derecha, que es lo que hace `construir` en la parte B.

### A.10 Casos de prueba

Están en `PruebasHuellasTest.scala`, cinco por función, con el valor esperado calculado a mano. Los de `huellasPar` y `similitudesPar` comparan con la versión secuencial. `SimilitudTest` y `SimilitudParTest` agregan las pruebas de contrato con los dos ejemplos del enunciado.

| Función | Los cinco casos |
|---|---|
| `normalizar` | cadena vacía; solo signos; conserva dígitos; el guion separa; saltos de línea y tabuladores |
| `fragmentos` | vector vacío; menos de $k$ palabras; exactamente $k$ palabras; $k = 1$; conserva repetidos |
| `huella` | documento vacío; quita repetidos; sin repetidos tiene $t - k + 1$; $k$ mayor que $t$; patrón alternado |
| `huellas` | corpus vacío; una por documento; conserva el orden; documentos cortos dan vacío; documentos iguales |
| `jaccard` | dos vacías; una vacía; iguales; subconjunto; un común de tres |
| `huellasPar` | corpus vacío; un documento; cantidad impar; documentos cortos; corpus al azar |
| `parejas` | cero documentos; uno; dos; tres en orden; veinte |
| `similitudesPar` | sin parejas; corte uno; corte cero termina; corte grande; una pareja |
| `fusionar` | dos vacíos; izquierdo vacío; claves distintas; une conjuntos; mismo índice |
## Parte B: similitudes, índice invertido, candidatas, ranking y detectores

Este informe argumenta que cada función de la parte B hace lo que el enunciado
pide. Se usa el método del curso: especificar con matemáticas qué debe devolver
la función y demostrar que el programa lo devuelve, por inducción donde hay
recursión y por razonamiento directo sobre las funciones de alto orden donde no
la hay. Al final están las dos propiedades que más importan: una pareja que no
es candidata tiene Jaccard $0$, y por eso las dos soluciones dan el mismo
ranking.

## 0. Notación

Sea $H = (h_0, h_1, \ldots, h_{n-1})$ el vector de huellas, donde cada $h_i$ es
un conjunto de fragmentos. El índice de Jaccard de dos huellas es:

```math
J(A, B) =
\begin{cases}
0 & \text{si } |A \cup B| = 0 \\[4pt]
\dfrac{|A \cap B|}{|A \cup B|} & \text{en otro caso}
\end{cases}
```

Que $J$ valga $0$ cuando las dos huellas son vacías es lo que hace
`if (union == 0) 0.0 else ...` en `jaccard`. Se usarán dos hechos de $J$:

* **(J1)** $0 \le J(A, B) \le 1$.
* **(J2)** $J(A, B) > 0 \iff A \cap B \neq \emptyset$.

Demostración de (J2). Si $A \cap B \neq \emptyset$ entonces
$|A \cap B| \geq 1$, y como $A \cap B \subseteq A \cup B$ la unión tampoco es
vacía, así que $J = |A \cap B| / |A \cup B| > 0$. Si $A \cap B = \emptyset$,
el numerador es $0$: o la unión es vacía y $J = 0$ por definición, o no lo es
y $J = 0 / |A \cup B| = 0$.

Se usará también la especificación de `fusionar`, que está escrita en su
documentación y corresponde al informe de la parte A: para todo fragmento $g$,
$\text{fusionar}(I_1, I_2)(g) = I_1(g) \cup I_2(g)$, donde un fragmento que no
está en un índice se toma con el conjunto vacío.

## 1. `similitudes`

**Especificación.** Para un vector de parejas $P = (p_1, \ldots, p_m)$,

```math
\text{similitudes}(H, P) = \big( (i_1, j_1, J(h_{i_1}, h_{j_1})),\ \ldots,\ (i_m, j_m, J(h_{i_m}, h_{j_m})) \big)
\qquad \text{con } p_t = (i_t, j_t)
```

Es decir, una medición por pareja, en el mismo orden, con su Jaccard.

**Argumento.** El programa es `ps.map { case (i, j) => (i, j, jaccard(hs(i), hs(j))) }`.
Por inducción sobre el largo de $P$:

* **Caso base**, $P$ vacío: `map` de un vector vacío es vacío, y la
  especificación da $()$.
* **Paso**, $P' = P \mathbin{:+} (i, j)$: `map` aplica la función a los
  elementos de $P$ y luego al nuevo, y deja el resultado al final. Por la
  hipótesis de inducción, la parte de $P$ cumple la especificación, y el
  elemento nuevo es $(i, j, J(h_i, h_j))$, que es lo que pide.

## 2. `indiceInvertido`

**Especificación.** El índice invertido de $H$ es el mapa $\text{Idx}(H)$ que a
cada fragmento $g$ que aparece en alguna huella le asigna el conjunto de los
documentos que lo contienen:

```math
\text{Idx}(H)(g) = \{\, i \mid 0 \le i < n \ \land\ g \in h_i \,\}
\qquad \text{y sus claves son exactamente } \bigcup_i h_i
```

**Argumento.** El programa es un `foldLeft` externo sobre los documentos, que
dentro tiene un `foldLeft` interno sobre los fragmentos de cada uno.

*Invariante del ciclo externo.* Después de procesar los documentos
$0, \ldots, r-1$, el acumulado es $\text{Idx}(h_0, \ldots, h_{r-1})$.

* **Estado inicial** ($r = 0$): `Map()`, que es el índice de ningún documento.
* **Se conserva.** Sea $A_r = \text{Idx}(h_0, \ldots, h_{r-1})$ el acumulado al
  llegar al documento $r$ (en el código, `i`). El ciclo interno recorre $h_r$.
  Su invariante: tras procesar un subconjunto $S \subseteq h_r$, el acumulado
  $B_S$ cumple

  ```math
  B_S(g) = A_r(g) \cup \{r\} \ \text{ si } g \in S, \qquad B_S(g) = A_r(g) \ \text{ si } g \notin S
  ```

  Con $S = \emptyset$ vale porque $B_\emptyset = A_r$. Al procesar un
  fragmento nuevo $g' \in h_r \setminus S$, la línea
  `m.updated(g', m.getOrElse(g', Set()) + i)` cambia solo la clave $g'$, a
  $`B_S(g') \cup \{r\}`$, y las demás claves quedan igual; luego el invariante
  vale para $`S \cup \{g'\}`$. Como cada fragmento se procesa una sola vez, el
  orden en que el `Set` los entregue no importa.
* **Final.** Con $S = h_r$, $`B_{h_r}(g) = A_r(g) \cup \{r\}`$ para todo
  $g \in h_r$ y no cambia para los demás, que es $\text{Idx}(h_0, \ldots, h_r)$.

Cuando se agotan los documentos, $r = n$ y el acumulado es $\text{Idx}(H)$.
Termina porque los dos vectores son finitos. Las claves del mapa son solo
fragmentos que `updated` insertó, y se insertan solo los de alguna huella.

## 3. `parejasCandidatas`

**Especificación.** Una pareja $(i, j)$ con $i < j$ es *candidata* de un índice
$I$ cuando algún fragmento tiene a los dos documentos en su conjunto:

```math
C(I) = \{\, (i, j) \mid i < j \ \land\ \exists g.\ \{i, j\} \subseteq I(g) \,\}
```

La función debe devolver los elementos de $C(I)$, sin repetidos, en orden
lexicográfico.

**Argumento.** Para cada conjunto $I(g)$ del índice, el `for` genera
exactamente $`\{(i, j) \mid i, j \in I(g),\ i < j\}`$: los dos generadores
recorren todos los pares ordenados de $I(g) \times I(g)$ y la guarda deja los
de $i < j$. El `flatMap` junta esas listas, así que el vector resultante
contiene $(i, j)$ si y solo si existe un $g$ con $`\{i, j\} \subseteq I(g)`$ e
$i < j$, que es la definición de $C(I)$. Puede contener una pareja varias
veces, una por cada fragmento que los dos comparten. `distinct` deja una copia
de cada una y `sorted` las ordena con el orden natural de las tuplas
$(i, j)$, que es el lexicográfico.

## 4. `ranking`

**Especificación.** Dado un vector de mediciones $M$, un umbral $u$ y $p \ge 0$,
sea $`M_u = \{m \in M \mid \text{sim}(m) \ge u\}`$. El resultado es la lista de
$M_u$ ordenada de mayor a menor similitud, con los empates por $(i, j)$
creciente, de la cual se toman los primeros $p$ elementos.

**Argumento.** El orden que usa `sortBy` es el orden de la clave
$\kappa(m) = (-\text{sim}(m), i, j)$ con comparación lexicográfica. Ordenar por
$\kappa$ creciente es ordenar por similitud decreciente, y entre iguales por
$i$ y luego por $j$. Si las parejas $(i, j)$ del vector son todas distintas,
como lo son en las que producen `parejas` y `parejasCandidatas`, $\kappa$ es
inyectiva y el orden es total: la lista ordenada es **única**, no depende de
cómo llegue $M$. `filter` implementa $M_u$ y `take(p)` los primeros $p$.

## 5. `detectarDirecto` y `detectarConIndice`

**Especificación de la solución directa.** Con $`\text{Todas}(n) = \{(i, j) \mid 0 \le i < j < n\}`$:

```math
\text{Directo} = \text{ranking}\big(\text{similitudes}(H, \text{Todas}(n)),\ u,\ p\big)
```

`detectarDirecto` es exactamente esto, con $H$ = `huellas(c, k)` y
`parejas(c.length)` $= \text{Todas}(n)$. Su corrección sale de las secciones 1
y 4 por sustitución.

`detectarConIndice` calcula lo mismo pero con $C(\text{Idx}(H))$ en lugar de
$\text{Todas}(n)$:

```math
\text{ConIndice} = \text{ranking}\big(\text{similitudes}(H, C(\text{Idx}(H))),\ u,\ p\big)
```

Que esa sea una respuesta correcta, es decir igual a $\text{Directo}$, es la
parte que hay que demostrar, y es el contenido de las secciones 6 y 7.

## 6. Una pareja que no es candidata tiene Jaccard $0$

**Lema 1.** Para todo $0 \le i < j < n$:

```math
(i, j) \in C(\text{Idx}(H)) \iff J(h_i, h_j) > 0
```

**Demostración.**

* ($\Rightarrow$) Si $(i, j)$ es candidata, existe un $g$ con
  $`\{i, j\} \subseteq \text{Idx}(H)(g)`$. Por la especificación de
  `indiceInvertido` (sección 2), $g \in h_i$ y $g \in h_j$. Entonces
  $h_i \cap h_j \neq \emptyset$ y por (J2), $J(h_i, h_j) > 0$.
* ($\Leftarrow$) Si $J(h_i, h_j) > 0$, por (J2) existe $g \in h_i \cap h_j$.
  Por la especificación de `indiceInvertido`, $i \in \text{Idx}(H)(g)$ y
  $j \in \text{Idx}(H)(g)$, y como $i < j$, $(i, j)$ es candidata. $\square$

**Corolario (lo que pide el informe).** Si $(i, j)$ **no** es candidata,
entonces $J(h_i, h_j) = 0$. Es el contrapositivo del sentido ($\Leftarrow$).
Con palabras: si el índice no tiene ningún fragmento que ponga a $i$ y $j$
juntos, las dos huellas no comparten ningún fragmento, su intersección es
vacía y su Jaccard es $0$. Esto incluye el caso en que una de las dos huellas,
o las dos, son vacías (por ejemplo, un documento más corto que $k$): una huella
vacía no aparece en ningún conjunto del índice, así que nunca es candidata, y
su Jaccard con cualquier otra es $0$.

## 7. Las dos soluciones dan el mismo ranking

**Teorema.** Si $u > 0$, entonces $\text{ConIndice} = \text{Directo}$, como
vectores de mediciones y en el mismo orden.

**Demostración.** Sean $M_d = \text{similitudes}(H, \text{Todas}(n))$ y
$M_c = \text{similitudes}(H, C(\text{Idx}(H)))$. Como
$C(\text{Idx}(H)) \subseteq \text{Todas}(n)$, $M_c$ contiene a las mediciones
de $M_d$ cuya pareja es candidata, con el mismo valor, porque el Jaccard de una
pareja se calcula siempre igual. Falta ver qué hay en $M_d$ que no esté en
$M_c$: las mediciones de las parejas no candidatas. Por el corolario de la
sección 6, todas valen $0$.

Como $u > 0$, una medición de similitud $0$ no pasa el filtro
$\text{sim} \ge u$. Entonces:

```math
\{ m \in M_d \mid \text{sim}(m) \ge u \} = \{ m \in M_c \mid \text{sim}(m) \ge u \}
```

Los dos conjuntos filtrados son iguales. Por la sección 4, `ranking` los ordena
con un orden total, así que la lista ordenada es única, y el `take(p)` toma los
mismos primeros $p$ elementos. $\square$

**La hipótesis $u > 0$ es necesaria.** Con $u = 0$, el filtro $\text{sim} \ge 0$
deja pasar todo, incluidas las parejas de similitud $0$. `detectarDirecto`
las ve y puede devolverlas cuando $p$ es grande; `detectarConIndice` nunca las
ve, porque no son candidatas. Las dos soluciones dejan de coincidir. Las
pruebas del proyecto usan siempre umbrales positivos.

## 8. `indiceInvertidoPar`

**Enunciado.** Para todo $H$, $\text{indiceInvertidoPar}(H) = \text{Idx}(H)$.

**Dos observaciones previas.**

1. `parallel(a, b)` devuelve el par $(a, b)$ con los valores de las dos
   expresiones. Las dos son funciones puras: leen `hs`, que es inmutable, y
   construyen colecciones nuevas, sin variables compartidas. Por eso no hay
   carreras de datos ni dependencia del orden de ejecución, y el valor es el
   mismo que si se calcularan una después de la otra. La demostración puede
   tratar `parallel` como el par.
2. `desplazar(I, d)` suma $d$ a cada número de documento:
   $`\text{desplazar}(I, d)(g) = \{ i + d \mid i \in I(g) \}`$.

**Lema 2.** Sea $\text{construir}(d, e)$ el llamado interno (`desde` $= d$,
`hasta` $= e$) con $0 \le d \le e \le n$. Entonces, para todo fragmento $g$:

```math
\text{construir}(d, e)(g) = \{\, i \mid d \le i < e \ \land\ g \in h_i \,\}
```

**Demostración**, por inducción fuerte sobre $e - d$.

* **Caso base**, $e - d \le \text{base}$. El programa calcula
  `desplazar(indiceInvertido(hs.slice(d, e)), d)`. El vector
  $S = \text{hs.slice}(d, e)$ tiene en la posición $j$ a $h_{d+j}$, para
  $0 \le j < e - d$. Por la sección 2,
  $`\text{Idx}(S)(g) = \{ j \mid 0 \le j < e - d \land g \in h_{d+j} \}`$. Al
  sumarle $d$ a cada elemento, queda
  $`\{ d + j \mid \ldots \} = \{ i \mid d \le i < e \land g \in h_i \}`$.
  Incluye el rango vacío, $d = e$, que da el mapa vacío.
* **Paso**, $e - d > \text{base}$. Como $\text{base} \ge 1$, $e - d \ge 2$ y
  $q = \lfloor (d + e) / 2 \rfloor$ (`medio`) cumple $d < q < e$. Los dos
  rangos $[d, q)$ y $[q, e)$ son más pequeños que $[d, e)$, así que se aplica
  la hipótesis de inducción a las dos llamadas. Por la especificación de
  `fusionar`:

  ```math
  \text{construir}(d, e)(g) = \{ i \mid d \le i < q \land g \in h_i \} \cup \{ i \mid q \le i < e \land g \in h_i \} = \{ i \mid d \le i < e \land g \in h_i \}
  ```

  Las claves también coinciden: `fusionar` tiene como claves la unión de las
  de los dos índices, es decir, los fragmentos que están en alguna huella del
  rango. $\square$

**Conclusión.** `indiceInvertidoPar(hs)` es `construir(0, hs.length)`, y por el
Lema 2 con $d = 0$ y $e = n$ da $\text{Idx}(H)$, que es lo que calcula
`indiceInvertido(hs)` según la sección 2. $\square$

Que esté bien depende de dos cosas: que cada documento se desplace exactamente
una vez, en su hoja, y que `fusionar` sea una unión. Los números de la mitad
derecha no se corrigen de nuevo en las fusiones, porque ya llegan con sus
posiciones de `hs`.

## 9. `detectarDirectoPar` y `detectarConIndicePar`

Las dos son las versiones secuenciales con los llamados cambiados por sus
equivalentes paralelos. Cada uno cumple una igualdad con el secuencial.
`huellasPar` y `similitudesPar` son de la parte A, y aquí se usan por su
especificación, que es la que fija su documentación y verifican sus pruebas;
su demostración corresponde al informe de esa parte:

| Paralelo | Es igual a | Demostrado en |
|---|---|---|
| `huellasPar(c, k)` | `huellas(c, k)` | informe de la parte A |
| `similitudesPar(hs, ps, corte)` | `similitudes(hs, ps)`, para cualquier `corte` | informe de la parte A |
| `indiceInvertidoPar(hs)` | `indiceInvertido(hs)` | sección 8 |

Entonces:

```math
\begin{aligned}
\text{detectarDirectoPar}(c, k, u, p, \text{corte})
 &= \text{ranking}(\text{similitudesPar}(\text{huellasPar}(c, k), \text{parejas}(n), \text{corte}), u, p) \\
 &= \text{ranking}(\text{similitudes}(\text{huellas}(c, k), \text{parejas}(n)), u, p)
  = \text{detectarDirecto}(c, k, u, p)
\end{aligned}
```

```math
\begin{aligned}
\text{detectarConIndicePar}(c, k, u, p, \text{corte})
 &= \text{ranking}(\text{similitudesPar}(hs, \text{parejasCandidatas}(\text{indiceInvertidoPar}(hs)), \text{corte}), u, p) \\
 &= \text{ranking}(\text{similitudes}(hs, \text{parejasCandidatas}(\text{indiceInvertido}(hs))), u, p)
  = \text{detectarConIndice}(c, k, u, p)
\end{aligned}
```

con $hs = \text{huellas}(c, k)$, en la segunda igualdad de cada bloque. Por las
secciones 5 y 7, los cuatro detectores dan el mismo resultado cuando $u > 0$,
y las dos versiones paralelas lo dan **para cualquier valor de `corte`**.

## 10. Casos de prueba propios

En `PruebasIndiceTest.scala`, cinco por función. Los valores esperados están
calculados a mano. Las pruebas con corpus al azar comparan una versión contra
otra, así que no dependen de qué números salgan.

| Función | Los cinco casos |
|---|---|
| `similitudes` | sin parejas; huellas iguales dan 1.0; conserva el orden de las parejas recibidas; huellas vacías dan 0.0; una medición por pareja y todas entre 0 y 1 |
| `indiceInvertido` | sin huellas; un documento; fragmento compartido; documento vacío que ocupa posición; claves igual a la unión de las huellas |
| `parejasCandidatas` | índice vacío; fragmento en un solo documento; tres documentos que comparten dan tres parejas; sin repetidas y en orden; candidatas exactamente las de Jaccard mayor que 0 (Lema 1) |
| `ranking` | sin mediciones; el umbral deja pasar la igual; empate por `i` y `j`; `p` cero, uno y mayor que el total; no depende del orden de entrada |
| `detectarDirecto` | corpus vacío; un documento; el caso A, B, C con 0.5; umbral alto; `p` corta después de ordenar |
| `detectarConIndice` | corpus vacío; el caso A, B, C; sin fragmentos compartidos; igual a la directa con copias parciales; documentos más cortos que $k$ |
| `indiceInvertidoPar` | sin huellas; un documento; la mitad derecha conserva sus posiciones (40 huellas); igual a la secuencial en tamaños 0, 1, 2, 15, 16, 17, 33, 100 y 257; un fragmento en documentos de ambos lados (70 huellas) |
| `detectarDirectoPar` | corpus vacío; caso A, B, C; igual a la secuencial con cortes 1, 2, 7, 50 y 100000; corte cero; respeta umbral y `p` |
| `detectarConIndicePar` | corpus vacío; caso A, B, C; sin candidatas y con más documentos que la base; las cuatro versiones coinciden con 70 documentos; igual con cualquier corte |

Los casos de `indiceInvertidoPar` usan más de 16 huellas a propósito: con la
`base` de 16, un corpus pequeño se resuelve entero en la hoja, sin partirse, y
el error de desplazamiento que el Lema 2 cuida no tendría dónde aparecer.
