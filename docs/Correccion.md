# Corrección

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
