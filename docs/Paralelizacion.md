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

Los tiempos salen de `Medicion.scala`, que mide con ScalaMeter:
`withWarmer(new Warmer.Default) measure { ... }`. ScalaMeter calienta la JVM
hasta que los tiempos se estabilizan y después mide, y devuelve el tiempo en
milisegundos. El programa se ejecutó desde IntelliJ (tarea de Gradle
`Medicion.main()`) con una medición de ScalaMeter por punto, así que cada cifra
es la que reporta ScalaMeter para ese punto, y no una mediana de varias
corridas. Por eso las diferencias pequeñas, de unos pocos por ciento, no deben
leerse como ganancias reales. El corpus de cada tamaño se genera una sola vez
y lo comparten las versiones secuencial y paralela. Un 10 % de los documentos
son copias parciales (80 % de palabras iguales) de otros.

| Parámetro | Valor |
|---|---|
| Palabras por documento, `t` | 500 |
| Vocabulario, `v` | 40 |
| Tamaño de fragmento, `k` | 4 |
| Corte | 1000 |
| Umbral y `p` | 0.2 y 20 |
| Procesadores que reporta la JVM | 12 |
| Versión de la JVM | 17.0.20.1 |
| Mediciones por punto | 1 de ScalaMeter (`Warmer.Default`) |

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
| 50 | 36.5 | 26.4 | 27.8 | 1.39 |
| 100 | 127.4 | 33.5 | 73.7 | 3.81 |
| 200 | 492.7 | 86.1 | 82.5 | 5.72 |
| 400 | 1945.4 | 372.0 | 80.9 | 5.23 |

### Tabla 2: los dos algoritmos secuenciales

| Docs `n` | Parejas totales | Candidatas | Supervivencia (%) | Directo (ms) | Con índice (ms) |
|---|---|---|---|---|---|
| 50 | 1225 | 122 | 9.96 | 35.2 | 34.4 |
| 100 | 4950 | 466 | 9.41 | 125.5 | 72.2 |
| 200 | 19900 | 1704 | 8.56 | 508.9 | 175.0 |
| 400 | 79800 | 7098 | 8.89 | 1701.7 | 433.1 |

### Tabla 3: solución con índice, secuencial contra paralela

| Docs `n` | Con índice (ms) | Con índice paralela (ms) | Aceleración (%) | Speedup |
|---|---|---|---|---|
| 50 | 31.4 | 32.6 | -3.8 | 0.96 |
| 100 | 70.2 | 73.8 | -5.1 | 0.95 |
| 200 | 154.7 | 171.2 | -10.7 | 0.90 |
| 400 | 375.8 | 372.0 | 1.0 | 1.01 |

### Tabla 4: efecto del corte, con `n` = 400

| Corte | Directo paralelo (ms) | Con índice paralelo (ms) |
|---|---|---|
| 1 | 292.4 | 319.8 |
| 100 | 298.8 | 337.1 |
| 500 | 297.6 | 367.2 |
| 1000 | 291.9 | 354.4 |
| 5000 | 327.0 | 400.4 |
| 20000 | 500.9 | 471.6 |
| 100000 | 1891.0 | 470.4 |

### Tabla 5: parejas candidatas según `v` y `k`, con `n` = 200

| `v` | `k` | Parejas totales | Candidatas | Supervivencia medida (%) | Supervivencia del modelo (%) |
|---|---|---|---|---|---|
| 20 | 2 | 19900 | 19900 | 100.00 | 100.00 |
| 20 | 3 | 19900 | 19900 | 100.00 | 100.00 |
| 20 | 4 | 19900 | 15377 | 77.27 | 78.64 |
| 100 | 2 | 19900 | 19900 | 100.00 | 100.00 |
| 100 | 3 | 19900 | 4372 | 21.97 | 21.96 |
| 100 | 4 | 19900 | 75 | 0.38 | 0.25 |
| 500 | 2 | 19900 | 12622 | 63.43 | 63.06 |
| 500 | 3 | 19900 | 67 | 0.34 | 0.20 |
| 500 | 4 | 19900 | 20 | 0.10 | 0.00 |

### Tabla 6: cada etapa según `n`, en ms

`similitudes` se mide aquí sobre **todas** las parejas.

| Docs `n` | `huellas` | `huellasPar` | `similitudes` | `similitudesPar` | `indiceInvertido` | `indiceInvertidoPar` |
|---|---|---|---|---|---|---|
| 50 | 4.51 | 3.61 | 27.63 | 13.21 | 10.22 | 15.92 |
| 100 | 10.03 | 5.68 | 97.11 | 19.45 | 23.30 | 42.86 |
| 200 | 20.57 | 14.88 | 377.96 | 64.64 | 58.11 | 88.98 |
| 400 | 38.04 | 31.01 | 1608.02 | 262.72 | 104.83 | 221.17 |

### Tabla 7: perfil de la solución con índice, `n` = 400

| Etapa | Secuencial (ms) | Paralela (ms) | % del total secuencial |
|---|---|---|---|
| `huellas` | 39.43 | 21.02 | 10.7 |
| `indiceInvertido` | 106.23 | 264.01 | 28.8 |
| `parejasCandidatas` | 42.52 | no se paraleliza | 11.5 |
| `similitudes` | 180.75 | 29.82 | 49.0 |
| `ranking` | 0.03 | no se paraleliza | 0.0 |
| suma de etapas | 368.97 | | 100.0 |

## 4. Análisis

### 4.1 En qué tamaños gana el paralelismo

* **Solución directa:** gana en los cuatro tamaños. El speedup pasa de 1.39 con
  50 documentos a 3.81 con 100 y 5.72 con 200, y con 400 es 5.23. Con pocas
  parejas, el costo de crear y esperar tareas pesa más frente al trabajo
  repartido. Entre 200 y 400 el speedup deja de crecer; con una sola medición
  por punto no se puede decir si eso es ruido o un límite real, como que
  `huellasPar` solo use 2 tareas.
* **`similitudesPar`:** pasa de 2.09 con `n` = 50 a 6.12 con `n` = 400
  (Tabla 6). Es la etapa que mejor escala.
* **`huellasPar`:** gana entre 1.23 y 1.77. No puede pasar de 2 porque parte el
  corpus una sola vez.
* **`indiceInvertidoPar`:** pierde en los cuatro tamaños, con speedups entre
  0.47 y 0.65.
* **Solución con índice:** pierde con 50, 100 y 200 documentos, y con 400 queda
  prácticamente igual (1.0 %, dentro del ruido de una medición).

**Efecto de `t`.** Esta corrida solo usó `t` = 500, que está dentro del rango
del enunciado (300 a 1000). Con documentos más largos cada comparación cuesta
más y la sobrecarga de cada tarea debería pesar menos, pero como no se varió
`t` en esta medición, esa explicación no se comprobó.

### 4.2 Qué corte funciona mejor

En la solución directa los cortes de 1 a 1000 dan tiempos entre 291.9 y
298.8 ms, y el menor fue 1000 (291.9 ms). Esa diferencia es menor que el ruido
de una medición, así que toda esa zona es equivalente. La zona es ancha porque
cada comparación es costosa (unos 21 µs, 1701.7 ms entre 79800 parejas) frente
a lo que cuesta crear una tarea. Con cortes grandes quedan pocas tareas y se
desaprovechan los procesadores: con 5000 hay 16 hojas (327.0 ms), con 20000
solo 4 (500.9 ms), y con 100000, mayor que las 79800 parejas, todo es
secuencial (1891.0 ms).

En la solución con índice el mejor fue 1 (319.8 ms), y el tiempo sube con el
corte: 354.4 ms con 1000 y 400.4 ms con 5000. Hay 7098 candidatas, así que con
20000 y 100000 `similitudes` no se parte, y los dos tiempos (471.6 y
470.4 ms) son el mismo cálculo medido dos veces, lo que da una idea del ruido.
Para esta máquina y estos datos, un corte entre 1 y 1000 es razonable en las
dos soluciones; se dejó 1000 en las demás tablas.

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
entre $v$. La Tabla 5 coincide con el modelo, con una diferencia máxima de 1.37
puntos (`v` = 20, `k` = 4). Cuando casi ninguna pareja al azar comparte
fragmentos, quedan las 20 copias parciales, que son el 0.10 % medido con
`v` = 500 y `k` = 4.

Se trabajó con `v` = 40 y `k` = 4, donde sobrevive entre el 8.56 % y el
9.96 % de las parejas, dentro del rango de 5 % a 80 % del enunciado.

### 4.4 Índice contra paralelismo

Con 400 documentos el paralelismo rinde más: la directa paralela tiene un
speedup de 5.23 (Tabla 1), y el índice secuencial es 3.93 veces más rápido que
la directa secuencial (1701.7 / 433.1). El índice hace unas 11 veces menos
comparaciones (7098 contra 79800), pero hay que construirlo y generar las
candidatas. Su ventaja crece con `n`: 1.02, 1.74, 2.91 y 3.93.

### 4.5 ¿Se acumulan las dos ganancias?

No. Con 400 documentos, el índice paralelo (372.0 ms) prácticamente no mejora
al índice secuencial (375.8 ms) y solo iguala a la directa paralela
(372.0 ms), aunque hace 11 veces menos comparaciones. La Tabla 7 muestra a
dónde se fue el trabajo:

* `similitudes`, que era el 49.0 %, sí se reparte: de 180.75 a 29.82 ms.
* `indiceInvertido` empeora, de 106.23 a 264.01 ms, y pasa a dominar el tiempo
  de la versión paralela.
* `huellas` mejora poco, de 39.43 a 21.02 ms.
* `parejasCandidatas` sigue secuencial, con 42.52 ms.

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
más `ranking`, $f = 0.115$. Con $P = 12$ el techo es 5.29, y con infinitos
procesadores, 8.67. Lo medido fue 1.01 en la Tabla 3 y 1.21 en la corrida final
del programa (419.7 contra 346.9 ms). Las dos mediciones de la misma función
difieren, lo que da una idea del ruido. En cualquier caso se está muy lejos del
techo. Con $S = 1.21$, la fracción secuencial implícita es

```math
f_{\text{obs}} = \frac{1/S - 1/P}{1 - 1/P} = 0.811
```

La ley supone que paralelizar no agrega trabajo y que lo paralelizado se
reparte entre los 12 procesadores. Aquí no se cumple: `indiceInvertidoPar`
agrega trabajo y `huellasPar` solo crea 2 tareas.

**Solución directa.** Casi todo el tiempo es `similitudes`. El speedup medido
de 5.23 con $P = 12$ equivale a $f_{\text{obs}} = 0.118$. La distancia hasta 12
viene de `huellasPar`, limitada a 2 tareas, de las partes secuenciales y del
costo de coordinar tareas. Además, los 12 procesadores que reporta la JVM
pueden ser lógicos y no núcleos físicos.