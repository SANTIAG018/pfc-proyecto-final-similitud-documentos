# Informe de paralelización

## 1. Qué se paralelizó

| Función | Tipo de paralelismo | Cómo reparte el trabajo |
|---|---|---|
| `huellasPar` | de datos | Cada documento se resume sin mirar a los demás. El corpus se parte en dos mitades **una sola vez**, así que hay a lo sumo 2 tareas. |
| `similitudesPar` | de tareas, dividir y vencer | El vector de parejas se parte por la mitad hasta que quedan menos de `corte` parejas, que se resuelven con `similitudes`. Los resultados se pegan en orden con `++`. |
| `indiceInvertidoPar` | de tareas, dividir y vencer | El rango de documentos se parte hasta trozos de 16 o menos (`base = 16`). Cada hoja construye su índice y lo desplaza a sus posiciones reales, y al volver se une con `fusionar`. |
| `detectarDirectoPar` | composición | `huellasPar` y `similitudesPar` sobre todas las parejas. |
| `detectarConIndicePar` | composición | `huellasPar`, `indiceInvertidoPar` y `similitudesPar` sobre las candidatas. |

El desplazamiento de `indiceInvertidoPar` se hace una sola vez, en las hojas.
Así `fusionar` recibe índices ya numerados con las posiciones del corpus. La
alternativa, desplazar el índice derecho en cada fusión, agregaría un recorrido
secuencial en cada nivel.

**Lo que no se paralelizó.** `parejas` solo genera tuplas, que es barato frente
a calcular un Jaccard por cada una. `parejasCandidatas` no tiene versión
paralela en el enunciado. `ranking` filtra y ordena en 0.02 ms.

## 2. Cómo se midió

Los tiempos salen de `Medicion.scala`. El programa se compiló con
`gradlew classes` y se ejecutó con `java -cp`. Cada punto tiene 5 ejecuciones de
calentamiento, que se descartan, y 15 medidas, de las que se reporta la
mediana. El corpus de cada tamaño se genera una sola vez y lo comparten las
versiones secuencial y paralela. Un 10 % de los documentos son copias parciales
(80 % de palabras iguales) de otros.

| Parámetro | Valor |
|---|---|
| Palabras por documento, `t` | 500 |
| Vocabulario, `v` | 40 |
| Tamaño de fragmento, `k` | 4 |
| Corte | 1000 |
| Umbral y `p` | 0.2 y 20 |
| Procesadores que reporta la JVM | 12 |
| Versión de la JVM | 21 |

En las ocho filas de las Tablas 1 y 3, la versión paralela devolvió exactamente
lo mismo que la secuencial.

```math
\text{Aceleración (\%)} = \frac{T_{\text{sec}} - T_{\text{par}}}{T_{\text{sec}}} \times 100,
\qquad
S = \frac{T_{\text{sec}}}{T_{\text{par}}}
```

Una aceleración negativa indica que la versión paralela es más lenta.

## 3. Resultados

### Tabla 1: solución directa, secuencial contra paralela

| Docs `n` | Secuencial (ms) | Paralela (ms) | Aceleración (%) | Speedup |
|---|---|---|---|---|
| 50 | 48.6 | 25.7 | 47.1 | 1.89 |
| 100 | 156.0 | 36.5 | 76.6 | 4.27 |
| 200 | 511.7 | 106.3 | 79.2 | 4.81 |
| 400 | 2520.6 | 367.6 | 85.4 | 6.86 |

### Tabla 2: los dos algoritmos secuenciales

| Docs `n` | Parejas totales | Candidatas | Supervivencia (%) | Directo (ms) | Con índice (ms) |
|---|---|---|---|---|---|
| 50 | 1225 | 133 | 10.86 | 39.0 | 39.9 |
| 100 | 4950 | 446 | 9.01 | 142.9 | 92.2 |
| 200 | 19900 | 1716 | 8.62 | 555.0 | 177.6 |
| 400 | 79800 | 7128 | 8.93 | 2398.5 | 466.4 |

### Tabla 3: solución con índice, secuencial contra paralela

| Docs `n` | Con índice (ms) | Con índice paralela (ms) | Aceleración (%) | Speedup |
|---|---|---|---|---|
| 50 | 32.1 | 41.2 | -28.2 | 0.78 |
| 100 | 73.9 | 83.1 | -12.6 | 0.89 |
| 200 | 175.4 | 197.3 | -12.5 | 0.89 |
| 400 | 429.7 | 412.4 | 4.0 | 1.04 |

### Tabla 4: efecto del corte, con `n` = 400

| Corte | Directo paralelo (ms) | Con índice paralelo (ms) |
|---|---|---|
| 1 | 409.4 | 490.3 |
| 100 | 402.9 | 446.0 |
| 500 | 396.3 | 479.9 |
| 1000 | 420.5 | 468.1 |
| 5000 | 497.0 | 585.1 |
| 20000 | 881.6 | 666.3 |
| 100000 | 2963.5 | 626.2 |

### Tabla 5: parejas candidatas según `v` y `k`, con `n` = 200

| `v` | `k` | Parejas totales | Candidatas | Supervivencia medida (%) | Supervivencia del modelo (%) |
|---|---|---|---|---|---|
| 20 | 2 | 19900 | 19900 | 100.00 | 100.00 |
| 20 | 3 | 19900 | 19900 | 100.00 | 100.00 |
| 20 | 4 | 19900 | 15319 | 76.98 | 78.64 |
| 100 | 2 | 19900 | 19900 | 100.00 | 100.00 |
| 100 | 3 | 19900 | 4315 | 21.68 | 21.96 |
| 100 | 4 | 19900 | 71 | 0.36 | 0.25 |
| 500 | 2 | 19900 | 12562 | 63.13 | 63.06 |
| 500 | 3 | 19900 | 59 | 0.30 | 0.20 |
| 500 | 4 | 19900 | 20 | 0.10 | 0.00 |

### Tabla 6: cada etapa según `n`, en ms

`similitudes` se mide aquí sobre **todas** las parejas.

| Docs `n` | `huellas` | `huellasPar` | `similitudes` | `similitudesPar` | `indiceInvertido` | `indiceInvertidoPar` |
|---|---|---|---|---|---|---|
| 50 | 7.44 | 4.35 | 49.65 | 24.55 | 13.36 | 23.98 |
| 100 | 12.96 | 8.78 | 147.91 | 25.65 | 44.28 | 52.18 |
| 200 | 26.39 | 20.52 | 555.02 | 86.25 | 75.13 | 123.62 |
| 400 | 54.21 | 41.43 | 2318.51 | 336.35 | 155.12 | 275.06 |

### Tabla 7: perfil de la solución con índice, `n` = 400

| Etapa | Secuencial (ms) | Paralela (ms) | % del total secuencial |
|---|---|---|---|
| `huellas` | 55.15 | 40.49 | 12.0 |
| `indiceInvertido` | 147.89 | 255.90 | 32.2 |
| `parejasCandidatas` | 50.60 | no se paraleliza | 11.0 |
| `similitudes` | 205.12 | 41.93 | 44.7 |
| `ranking` | 0.02 | no se paraleliza | 0.0 |
| suma de etapas | 458.78 | | 100.0 |

## 4. Análisis

### 4.1 En qué tamaños gana el paralelismo

* **Solución directa:** gana en los cuatro tamaños, y la ganancia crece con
  `n`, de un speedup de 1.89 con 50 documentos a 6.86 con 400. Con pocas
  parejas, el costo de crear y esperar tareas pesa más frente al trabajo
  repartido.
* **`similitudesPar`:** pasa de 2.02 con `n` = 50 a 6.89 con `n` = 400
  (Tabla 6). Es la etapa que mejor escala.
* **`huellasPar`:** gana entre 1.29 y 1.71. No puede pasar de 2 porque parte el
  corpus una sola vez.
* **`indiceInvertidoPar`:** pierde en los cuatro tamaños.
* **Solución con índice:** pierde con 50, 100 y 200 documentos, y apenas gana
  con 400 (4.0 %).

**Efecto de `t`.** En una corrida anterior en la misma máquina, con `t` = 200,
`v` = 100 y `k` = 3, el speedup de la solución directa fue 1.44, 3.80, 4.85 y
5.56. Con `t` = 500 fue 1.89, 4.27, 4.81 y 6.86. Comparar dos documentos más
largos cuesta más, así que la sobrecarga de cada tarea pesa menos. La
comparación es orientativa, porque entre las dos corridas también cambiaron
`v` y `k`.

### 4.2 Qué corte funciona mejor

En la solución directa el mejor fue 500 (396.3 ms), y entre 1 y 1000 los
tiempos quedan entre 396.3 y 420.5 ms. La zona es ancha porque cada comparación
es costosa (unos 30 µs, 2398.5 ms entre 79800 parejas) frente a lo que cuesta
crear una tarea. Con cortes grandes quedan pocas tareas y se desaprovechan los
procesadores: con 20000 solo hay 4 hojas (881.6 ms), y con 100000, mayor que
las 79800 parejas, todo es secuencial (2963.5 ms).

En la solución con índice el mejor fue 100 (446.0 ms). Hay 7128 candidatas, así
que con 20000 y 100000 `similitudes` no se parte, y la diferencia entre esos
dos tiempos (666.3 y 626.2 ms) es ruido de medición.

### 4.3 Efecto de `v` y `k`

Dos documentos al azar de $t$ palabras tienen unos $t - k + 1$ fragmentos cada
uno, tomados de $v^k$ posibles. El número esperado de fragmentos compartidos y
la probabilidad de que la pareja sea candidata son, aproximadamente,

```math
\lambda \approx \frac{(t - k + 1)^2}{v^k},
\qquad
P(\text{candidata}) \approx 1 - e^{-\lambda}
```

$k$ pesa como exponente y $v$ como base: subir $k$ en uno divide $\lambda$ casi
entre $v$. La Tabla 5 coincide con el modelo, con una diferencia máxima de 1.66
puntos (`v` = 20, `k` = 4). Cuando casi ninguna pareja al azar comparte
fragmentos, quedan las 20 copias parciales, que son el 0.10 % medido con
`v` = 500 y `k` = 4.

Se trabajó con `v` = 40 y `k` = 4, donde sobrevive entre el 8.62 % y el
10.86 % de las parejas, dentro del rango de 5 % a 80 % del enunciado.

### 4.4 Índice contra paralelismo

Con 400 documentos el paralelismo rinde más: la directa paralela tiene un
speedup de 6.86 (Tabla 1), y el índice secuencial es 5.14 veces más rápido que
la directa secuencial (2398.5 / 466.4). El índice hace unas 11 veces menos
comparaciones (7128 contra 79800), pero hay que construirlo y generar las
candidatas. Su ventaja crece con `n`: 0.98, 1.55, 3.13 y 5.14.

### 4.5 ¿Se acumulan las dos ganancias?

Casi nada. Con 400 documentos, el índice paralelo (412.4 ms) apenas mejora al
índice secuencial (429.7 ms) y sigue siendo más lento que la directa paralela
(367.6 ms). La Tabla 7 muestra a dónde se fue el trabajo:

* `similitudes`, que era el 44.7 %, sí se reparte: de 205.12 a 41.93 ms.
* `indiceInvertido` empeora, de 147.89 a 255.90 ms, y pasa a dominar el tiempo
  de la versión paralela.
* `huellas` mejora poco, de 55.15 a 40.49 ms.
* `parejasCandidatas` sigue secuencial, con 50.60 ms.

**Por qué el índice paralelo es más lento.** Sea $N$ el número de entradas
(documento, fragmento). Las hojas hacen el mismo trabajo que la versión
secuencial y además desplazan. Luego cada nivel de `fusionar` vuelve a recorrer
el índice derecho. La última fusión recorre unas $N/2$ entradas en un solo
hilo, la anterior $N/4$, y así sucesivamente. El camino crítico queda del orden
de $N$, igual que el trabajo secuencial, así que más procesadores no lo
reducen.

### 4.6 Ley de Amdahl

```math
S(P) = \frac{1}{f + \dfrac{1 - f}{P}} \qquad \xrightarrow{P \to \infty} \qquad \frac{1}{f}
```

**Solución con índice.** La fracción sin paralelizar se mide: `parejasCandidatas`
más `ranking`, $f = 0.110$. Con $P = 12$ el techo es 5.42, y con infinitos
procesadores, 9.06. Lo medido fue 1.04 en la Tabla 3 y 1.25 en la corrida final
del programa (569.9 contra 456.3 ms). Las dos mediciones de la misma función
difieren, lo que da una idea del ruido. En cualquier caso se está muy lejos del
techo. Con $S = 1.25$, la fracción secuencial implícita es

```math
f_{\text{obs}} = \frac{1/S - 1/P}{1 - 1/P} = 0.783
```

La ley supone que paralelizar no agrega trabajo y que lo paralelizado se
reparte entre los 12 procesadores. Aquí no se cumple: `indiceInvertidoPar`
agrega trabajo y `huellasPar` solo crea 2 tareas.

**Solución directa.** Casi todo el tiempo es `similitudes`. El speedup medido
de 6.86 con $P = 12$ equivale a $f_{\text{obs}} = 0.068$. La distancia hasta 12
viene de `huellasPar`, limitada a 2 tareas, de las partes secuenciales y del
costo de coordinar tareas. Además, los 12 procesadores que reporta la JVM
pueden ser lógicos y no núcleos físicos.
