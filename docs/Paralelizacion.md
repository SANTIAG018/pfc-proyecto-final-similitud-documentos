# Informe de paralelización
## Parte A: `huellasPar` y `similitudesPar`

Este informe cubre `huellasPar` y `similitudesPar`. `indiceInvertidoPar` y los detectores son de la parte B, y se usan aquí solo como cajas negras.

### A.1 Qué se paralelizó

| Función | Tipo de paralelismo | Cómo reparte el trabajo |
|---|---|---|
| `huellasPar` | de datos | Cada documento se resume sin mirar a los demás. Se parte el corpus en dos mitades con `splitAt` y cada mitad se resume en una tarea. **Se parte una sola vez**, así que hay a lo sumo 2 trozos de trabajo, sin importar cuántos núcleos tenga la máquina. |
| `similitudesPar` | de tareas, divide y vencerás | Se parte el vector de parejas por la mitad y las dos mitades se resuelven en paralelo con `parallel`, hasta que quedan menos de `corte` parejas, que se resuelven con `similitudes`. Los resultados se pegan en orden con `++`. |

La estructura de `similitudesPar` es un árbol: las hojas tienen entre unas `corte / 2` y `corte - 1` parejas, así que el número de tareas es del orden de $\frac{n(n-1)/2}{\text{corte}}$, y su profundidad es del orden de $\log_2\!\big(\tfrac{n(n-1)/2}{\text{corte}}\big)$. Con un `corte` pequeño se crean muchas tareas y cada una hace poco; con uno grande se crean pocas y los núcleos se desaprovechan.

**Lo que no se paraleliza, y por qué.**

* `parejas`: solo genera los pares $(i, j)$ y cuesta mucho menos que compararlos. La tabla de Amdahl de la sección A.3 mide cuánto es.
* `fragmentos` y `normalizar`: `fragmentos` es una recursión lineal en la que cada llamado depende del siguiente, así que por su estructura no se reparte. Ambas trabajan sobre un solo documento, y el paralelismo está en el nivel de arriba, `huellasPar`, que reparte los documentos.
* `jaccard` y `fusionar`: la primera es una comparación pequeña que se repite en cada pareja, y `fusionar` es un `foldLeft`, que recorre en orden.

### A.2 Cómo se midió

Los tiempos salen de `MedicionesHuellasSimilitudes.scala`, que está en el repositorio. Cada punto se mide varias veces: las primeras corridas se descartan (calentamiento de la JVM, que paga la compilación) y se reporta la **mediana** de las demás, que se deja arrastrar menos que el promedio por una pausa del recolector de basura. Los corpus se generan una sola vez por tamaño, con `corpusAlAzar`.

PEGAR AQUÍ la tabla "Condiciones de la medición" que imprime el script (t, v, k, corte de referencia, núcleos, hilos del pool, JVM y corridas).

Se usan dos medidas. La aceleración en porcentaje es el tiempo que se ahorra, y el factor es el cociente de tiempos:

```math
\text{Aceleración (\%)} = \frac{T_{\text{sec}} - T_{\text{par}}}{T_{\text{sec}}} \times 100,
\qquad
\text{Factor} = \frac{T_{\text{sec}}}{T_{\text{par}}}
```

Una aceleración negativa quiere decir que la versión paralela es más lenta.

### A.3 Resultados

PEGAR AQUÍ, tal como las imprime el script (cambiando `## ` por `#### ` en los títulos para que queden dentro de esta sección):

1. "Curva del corte", con el valor de `Mejor corte medido`.
2. "`huellas` contra `huellasPar`".
3. "`similitudes` contra `similitudesPar`".
4. "Efecto de `t`".
5. "Ley de Amdahl sobre huellas, parejas y similitudes".

### A.4 Ley de Amdahl

Si una fracción $s$ del tiempo secuencial no se reparte, con $N$ núcleos la aceleración máxima es:

```math
S(N) = \frac{1}{\,s + \dfrac{1 - s}{N}\,}, \qquad \lim_{N \to \infty} S(N) = \frac{1}{s}.
```

En `huellas -> parejas -> similitudes`, la fracción que no se reparte es `parejas`, así que $s = T_{\text{parejas}} / T_{\text{sec}}$. Como el script mide cada etapa, $s$ **se mide y no se supone**. La columna "Amdahl simple con N" usa esa fórmula.

Pero `huellasPar` parte el corpus una sola vez, y por eso reparte `huellas` en 2 trozos y no en $N$. La columna "Amdahl con huellasPar limitada a 2" lo tiene en cuenta:

```math
S_{\text{refinado}} = \frac{T_{\text{huellas}} + T_{\text{parejas}} + T_{\text{similitudes}}}{T_{\text{parejas}} + \dfrac{T_{\text{huellas}}}{\min(2, N)} + \dfrac{T_{\text{similitudes}}}{N}}
```

### A.5 Análisis

ESCRIBIR AQUÍ, con la salida de las tablas a la vista (te lo redacto cuando me pases la salida). Hay que contestar:

1. En qué tamaños `n` y `t` ganan `huellasPar` y `similitudesPar`, y en cuáles pesa más la sobrecarga de crear tareas.
2. Qué valor de `corte` funcionó mejor en tu máquina, y por qué: qué pasa con los cortes pequeños y con los grandes, mirando la curva.
3. Por qué `huellasPar` gana menos que `similitudesPar`, con el hecho de que se parte una sola vez.
4. Cuál es el techo de Amdahl que sale de la fracción $s$ medida, y cómo se compara con la aceleración medida.
## Parte B: índice invertido y detectores en paralelo

Este informe cubre `indiceInvertidoPar`, `detectarDirectoPar` y
`detectarConIndicePar`. `huellasPar` y `similitudesPar`, de las que dependen,
son de la parte A y aquí se usan como cajas negras.

La comparación de tiempos se hace sobre las funciones completas, desde el corpus
hasta el ranking, así que cada medición incluye las huellas.

## 1. Qué se paralelizó

### 1.1 `indiceInvertidoPar`: paralelismo de tareas, dividir y vencer

Se reparte el rango de documentos por la mitad y cada mitad se indexa en una
tarea, hasta llegar a trozos de 16 documentos o menos (`base = 16`), que se
resuelven con `indiceInvertido` secuencial. Al volver de la recursión, los dos
índices se fusionan con `fusionar`.

El detalle es el desplazamiento. El índice de un trozo se construye sobre un
vector que empieza en cero, y hay que sumar `desde` a cada número de documento.
Se hace una sola vez, en cada hoja. Así `fusionar` recibe índices ya
numerados con las posiciones de `hs` y no tiene que corregir nada: la
alternativa, desplazar el índice derecho en cada fusión, habría agregado un
recorrido secuencial completo en cada nivel.

### 1.2 `detectarDirectoPar`: dos etapas paralelas

* `huellasPar`: paralelismo de datos, cada mitad del corpus se resume por separado.
* `similitudesPar`: dividir y vencer sobre el vector de parejas, que es donde
  está el grueso del trabajo: $n(n-1)/2$ cálculos de Jaccard, independientes
  entre sí.

### 1.3 `detectarConIndicePar`: tres etapas paralelas

`huellasPar`, `indiceInvertidoPar` y `similitudesPar`, esta última sobre las
parejas candidatas.

### 1.4 Lo que no se paralelizó, y por qué

| Etapa | Por qué se dejó secuencial |
|---|---|
| `parejas(n)` | Genera $n(n-1)/2$ tuplas, un trabajo barato frente a calcular un Jaccard por cada una, que cuesta del orden de $t$. |
| `parejasCandidatas` | El enunciado no define una versión paralela, y las firmas no se cambian. Es una etapa que importa para Amdahl, ver la pregunta 6 de la sección 4.2. |
| `ranking` | Filtra y ordena un vector que ya se redujo al umbral. |

## 2. Cómo se midió

Los tiempos salen de `Medicion.scala`, que está en el repositorio, junto al
código de la solución. Cada punto se mide así:

* cinco ejecuciones de calentamiento, que se descartan, porque la primera
  paga la compilación de la JVM;
* 15 ejecuciones medidas, de las que se reporta la **mediana**, que
  se deja arrastrar menos que el promedio por una pausa del recolector de
  basura;
* el corpus de cada tamaño se genera una sola vez y lo usan las versiones
  secuencial y paralela, así que comparan lo mismo. Un 10 % de los documentos
  son copias parciales (80 % de palabras iguales) de otros.

Además, cada fila de las Tablas 1 y 3 comprueba que la versión paralela
devuelve exactamente el mismo vector que la secuencial.

| Parámetro | Valor |
|---|---|
| Palabras por documento, `t` | 200 |
| Vocabulario, `v` | 100 |
| Tamaño de fragmento, `k` | 3 |
| Corte | 1000 |
| Umbral y `p` | 0.2 y 20 |
| Procesadores de la máquina (los que reporta la JVM) | 12 |
| Versión de la JVM | 21 |
| Corridas por punto | 15 (mediana), 5 de calentamiento |

El programa se compiló con `gradlew classes` y se ejecutó con `java -cp`. En
las Tablas 1 y 3, las ocho filas comprobaron que la versión paralela devolvió
lo mismo que la secuencial.

Se usan dos medidas. La aceleración en porcentaje es el tiempo que se ahorra:

```math
\text{Aceleración (\%)} = \frac{T_{\text{sec}} - T_{\text{par}}}{T_{\text{sec}}} \times 100
```

Y el *speedup* es el cociente de tiempos, $S = T_{\text{sec}} / T_{\text{par}}$.
Una aceleración negativa quiere decir que la versión paralela es más lenta.

## 3. Resultados

### Tabla 1: la solución directa contra su versión paralela

| Docs `n` | Secuencial (ms) | Paralela (ms) | Aceleración (%) | Speedup |
|---|---|---|---|---|
| 50 | 14.2 | 9.5 | 32.8 | 1.49 |
| 100 | 45.2 | 12.2 | 73.1 | 3.72 |
| 200 | 161.7 | 32.9 | 79.7 | 4.92 |
| 400 | 685.7 | 113.2 | 83.5 | 6.06 |

### Tabla 2: los dos algoritmos secuenciales, y cuántas parejas sobreviven

| Docs `n` | Parejas totales | Candidatas | Supervivencia (%) | Directo (ms) | Con índice (ms) |
|---|---|---|---|---|---|
| 50 | 1225 | 52 | 4.24 | 12.7 | 12.1 |
| 100 | 4950 | 187 | 3.78 | 44.8 | 23.7 |
| 200 | 19900 | 753 | 3.78 | 163.0 | 53.5 |
| 400 | 79800 | 3109 | 3.90 | 692.8 | 133.2 |

### Tabla 3: la solución con índice, secuencial contra paralela

| Docs `n` | Con índice (ms) | Con índice paralela (ms) | Aceleración (%) | Speedup |
|---|---|---|---|---|
| 50 | 9.6 | 11.9 | -24.2 | 0.81 |
| 100 | 21.9 | 25.1 | -14.5 | 0.87 |
| 200 | 53.9 | 63.0 | -16.8 | 0.86 |
| 400 | 135.9 | 149.2 | -9.8 | 0.91 |

### Tabla 4: efecto del corte, con `n` = 400

| Corte | Directo paralelo (ms) | Con índice paralelo (ms) |
|---|---|---|
| 1 | 118.0 | 137.8 |
| 100 | 115.0 | 127.5 |
| 500 | 117.1 | 135.8 |
| 1000 | 120.4 | 137.2 |
| 5000 | 143.6 | 169.4 |
| 20000 | 252.6 | 160.2 |
| 100000 | 665.0 | 165.2 |

### Tabla 5: parejas candidatas según `v` y `k`, con `n` = 200

| `v` | `k` | Parejas totales | Candidatas | Supervivencia medida (%) | Supervivencia del modelo (%) |
|---|---|---|---|---|---|
| 20 | 2 | 19900 | 19900 | 100.00 | 100.00 |
| 20 | 3 | 19900 | 19727 | 99.13 | 99.26 |
| 20 | 4 | 19900 | 4143 | 20.82 | 21.54 |
| 100 | 2 | 19900 | 19507 | 98.03 | 98.09 |
| 100 | 3 | 19900 | 750 | 3.77 | 3.84 |
| 100 | 4 | 19900 | 28 | 0.14 | 0.04 |
| 500 | 2 | 19900 | 2990 | 15.03 | 14.65 |
| 500 | 3 | 19900 | 25 | 0.13 | 0.03 |
| 500 | 4 | 19900 | 20 | 0.10 | 0.00 |

La última columna sale del modelo de la pregunta 3 de la sección 4.2.

### Perfil por etapas de la solución con índice, con `n` = 400

| Etapa | Secuencial (ms) | Paralela (ms) | % del total secuencial |
|---|---|---|---|
| `huellas` | 16.15 | 13.01 | 14.9 |
| `indiceInvertido` | 41.70 | 88.47 | 38.5 |
| `parejasCandidatas` | 15.87 | no se paraleliza | 14.6 |
| `similitudes` | 34.68 | 12.78 | 32.0 |
| `ranking` | 0.01 | no se paraleliza | 0.0 |
| suma de etapas | 108.41 | | 100 |

### Resumen para la ley de Amdahl

| Magnitud | Valor |
|---|---|
| `detectarConIndice` completo (ms) | 150.5 |
| `detectarConIndicePar` completo (ms) | 160.2 |
| Speedup medido | 0.94 |
| Fracción de etapas sin paralelizar, $f$ | 0.146 |
| Speedup máximo de Amdahl con esa $f$ y $P = 12$ | 4.60 |
| Techo con infinitos núcleos, $1/f$ | 6.83 |
| Fracción secuencial implícita en el speedup medido | 1.070 |

## 4. Análisis

### 4.1 Cuánto trabajo reparte cada etapa

Para razonar sobre los resultados conviene separar el **trabajo** $T_1$ (el
tiempo con un solo núcleo) del **camino crítico** $T_\infty$ (el tiempo con
infinitos núcleos, la cadena más larga de pasos que dependen unos de otros).
El tiempo con $P$ núcleos no puede bajar de $\max(T_1/P,\ T_\infty)$.

**`similitudesPar` reparte bien.** Son $M$ comparaciones independientes, cada
una de costo $c_J \sim t$. El trabajo es $c_J M$ y el camino crítico es del
orden de $c_J \cdot \text{corte}$ más la profundidad del árbol, así que hay
paralelismo de sobra mientras $M$ sea grande frente a `corte`.

**`indiceInvertidoPar` reparte mal, y se puede ver por qué.** Sea $N$ el
número de pares (documento, fragmento) por indexar, $L \approx n / \text{base}$
el número de hojas, y $c_i$, $c_d$, $c_f$ el costo por entrada de insertar en
el índice, de desplazarlo y de fusionarlo.

* El trabajo secuencial es $c_i N$.
* El trabajo de la versión paralela es
  $`(c_i + c_d)\,N + c_f\,\dfrac{N}{2}\log_2 L`$: las hojas, más un recorrido
  de la mitad derecha de las entradas en cada nivel de fusión.
* Pero el camino crítico incluye todas las fusiones de la rama más cargada, y
  `fusionar` recorre el índice derecho completo: la última fusión recorre
  $N/2$ entradas, la anterior $N/4$, y así:

```math
T_\infty \;\gtrsim\; c_f \left( \frac{N}{2} + \frac{N}{4} + \cdots \right) \;\approx\; c_f\, N \left(1 - \frac{1}{L}\right)
```

Eso es del mismo orden que $c_i N$, el tiempo de hacerlo todo secuencial. De
ahí sale una cota sobre la aceleración de esta etapa, por muchos núcleos que
haya:

```math
S_{\text{índice}} \;\lesssim\; \frac{c_i\, N}{c_f\, N\,(1 - 1/L)} \;\approx\; \frac{c_i}{c_f}
```

Si insertar una entrada y fusionar una entrada cuestan algo parecido, la
fusión es una reducción secuencial sobre toda la salida y el índice paralelo no
puede ser mucho más rápido que el secuencial, y con pocos núcleos puede ser
más lento porque hace más trabajo ($T_1$ es mayor). La medición lo confirma, y con más fuerza de lo previsto: en el perfil por
etapas, `indiceInvertido` tarda 41.70 ms y su versión paralela 88.47 ms, algo
más del doble.

### 4.2 Respuestas a las seis preguntas

**1. ¿En qué tamaños gana el paralelismo?** En la solución directa gana en
los cuatro tamaños medidos (Tabla 1), y la ganancia crece con `n`: ahorra
32.8 % con $n = 50$ (speedup 1.49) y 83.5 % con $n = 400$ (speedup 6.06). Con
pocas parejas, el costo de crear y esperar tareas pesa más frente al cálculo
repartido. En la solución con índice no gana en ninguno (Tabla 3): la versión
paralela es entre 9.8 % y 24.2 % más lenta.

**2. ¿Qué corte funciona mejor?** En la Tabla 4 el menor tiempo se obtuvo con
corte 100 en las dos soluciones (115.0 ms y 127.5 ms). En la directa, los
cortes de 1 a 1000 quedan entre 115.0 y 120.4 ms, una zona ancha en la que
elegir el corte casi no importa. Desde ahí empeora, porque quedan pocas
tareas: con 20000 solo hay 4 hojas (252.6 ms), y con 100000, mayor que las
79800 parejas, todo es secuencial (665.0 ms, cercano a los 685.7 ms de la
secuencial). La regla de dejar entre 4 y 8 tareas por procesador, un corte de
unos 830 a 1660 parejas, cae en el borde de esa zona. Con índice hay unas 3100
candidatas, así que los cortes 5000, 20000 y 100000 ejecutan lo mismo
(`similitudes` sin partir), y las diferencias entre sus tiempos, de 160.2 a
169.4 ms, son ruido de medición.

**3. ¿Qué efecto tienen `v` y `k` sobre las parejas candidatas?**

#### Un modelo para la supervivencia

Dos documentos al azar de $t$ palabras tienen unos $t - k + 1$ fragmentos cada
uno, tomados de $v^k$ fragmentos posibles. Si las palabras se eligen
uniformes e independientes, el número esperado de fragmentos que comparten es

```math
\lambda \;\approx\; \frac{(t - k + 1)^2}{v^k}
```

y, como las coincidencias raras se reparten casi como una Poisson, la
probabilidad de que la pareja sea candidata, es decir de que compartan al
menos un fragmento, es

```math
P(\text{candidata}) \;\approx\; 1 - e^{-\lambda}
```

Es un modelo aproximado: ignora los fragmentos repetidos dentro de un
documento y no cuenta las parejas formadas por una copia y su original, que
suman unas $c$ parejas más ($c$ = número de copias). Dice lo siguiente:

* $v$ y $k$ entran en el denominador como $v^k$, así que **$k$ pesa como un
  exponente y $v$ como una base**: subir $k$ en uno divide $\lambda$ casi
  entre $v$, y duplicar $v$ lo divide entre $2^k$.
* Con vocabulario chico y $k$ chico, $\lambda$ es grande y casi toda pareja
  comparte algo: la supervivencia tiende a 100 % y el índice no descarta nada.
  Con vocabulario grande o $k$ grande, $\lambda$ es casi cero y quedan solo
  las copias.

La Tabla 5 coincide bien con el modelo: en las nueve filas la diferencia es
menor de un punto porcentual. En tres de ellas, donde casi ninguna pareja al
azar comparte fragmentos, la diferencia es pequeña en puntos pero grande en
proporción, y la explican las 20 copias parciales: cada una es candidata con su
original, y 20 de 19900 es el 0.10 % que se mide con $v = 500$, $k = 4$, donde
el modelo sin copias predice 0.00 %.

**4. ¿Qué rinde más, el índice o el paralelismo?** Con $n = 400$, el
paralelismo rindió un poco más: la directa paralela es 6.06 veces más rápida
que la secuencial (Tabla 1), y el índice secuencial es 5.20 veces más rápido
que la directa (692.8 / 133.2, Tabla 2). El índice reduce las comparaciones de
79800 a 3109, unas 26 veces, pero el tiempo no baja tanto porque hay que
construir el índice y generar las candidatas. Su ventaja crece con `n` (1.05,
1.89, 3.05 y 5.20 en la Tabla 2), mientras que la del paralelismo está acotada
por el número de procesadores. Además depende de `v` y `k`: con $v = 20$,
$k = 2$ sobreviven todas las parejas y el índice no ahorra comparaciones.

**5. ¿Se acumulan las dos ganancias?** No en estas mediciones. Con $n = 400$,
el índice paralelo (149.2 ms) es más lento que el índice secuencial
(135.9 ms) y también que la directa paralela (113.2 ms), que fue la solución
más rápida. El perfil por etapas muestra por qué:

* `indiceInvertido`, el 38.5 % del tiempo secuencial, empeora de 41.70 a
  88.47 ms, por las fusiones de la sección 4.1.
* `similitudes`, el 32.0 %, sí mejora, de 34.68 a 12.78 ms (speedup 2.71).
  Con unas 3100 candidatas y corte 1000 solo se forman 4 tareas.
* `huellas`, el 14.9 %, apenas mejora, de 16.15 a 13.01 ms.
* `parejasCandidatas`, el 14.6 %, es secuencial.

**6. Ley de Amdahl.** Si una fracción $f$ del tiempo secuencial no se puede
paralelizar, con $P$ núcleos la aceleración máxima es

```math
S(P) = \frac{1}{f + \dfrac{1 - f}{P}} \qquad \xrightarrow{P \to \infty} \qquad \frac{1}{f}
```

La $f$ **se mide, no se supone**: es la suma de los porcentajes de las etapas
sin versión paralela, `parejasCandidatas` (14.6 %) y `ranking` (0.0 %), así que
$f = 0.146$. Con $P = 12$, Amdahl permite un speedup de hasta 4.60, y con
infinitos procesadores, de 6.83. El speedup medido de `detectarConIndicePar`
fue 0.94: la versión paralela es un poco más lenta que la secuencial. De lo
medido se puede despejar la fracción secuencial implícita,

```math
f_{\text{obs}} = \frac{1/S - 1/P}{1 - 1/P} = \frac{1/0.94 - 1/12}{1 - 1/12} \approx 1.070
```

Una fracción mayor que 1 no tiene sentido como fracción. Lo que indica es que
no se cumple un supuesto de la ley: que paralelizar no agrega trabajo. Aquí sí
lo agrega (desplazamientos, fusiones, colecciones intermedias y tareas), sobre
todo en `indiceInvertidoPar`. La cota de 4.60 supone además que todas las
demás etapas se reparten perfectamente entre los 12 procesadores, y no es así:
`huellasPar` solo crea dos tareas y `similitudesPar` aquí crea cuatro.

Los porcentajes del perfil son aproximados. Las etapas medidas por separado
suman 108.41 ms, menos que los 150.5 ms de la función completa. Una
explicación posible, que no se midió, es el trabajo del recolector de basura
cuando todas las etapas crean sus datos en la misma ejecución.
