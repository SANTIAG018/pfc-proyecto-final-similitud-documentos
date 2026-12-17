# Conclusiones

Integrantes: Juan Manuel Polania Navarro (202477452) y Kevin Santiago Palomino Murcia (202477200).
## Parte A: normalizar, fragmentos, huellas, jaccard, parejas, huellasPar, similitudesPar y fusionar

**Un error que los ejemplos normales no muestran.** En `similitudesPar` el caso base no puede ser solo "quedan menos de `corte` parejas". Con un `corte` de 1 o menos, un vector de una sola pareja no cumpliría esa condición y se partiría con `splitAt(0)`, que deja `(Vector(), ps)`. La mitad derecha sería igual al vector original y la función se llamaría a sí misma sin terminar nunca. Por eso agregué `ps.length < 2`: con 0 o 1 parejas no hay nada que partir. Con los ejemplos del enunciado y un `corte` razonable ese error no aparece, y solo salió al probar `corte` cero y uno a propósito. Aprendí que en una recursión en árbol no basta con tener un caso base: hay que comprobar que las dos mitades sean siempre estrictamente más chicas que el original, y esa es justo la parte que usa la demostración por inducción de `Correccion.md`. Algo parecido pasa con `fragmentos`: el enunciado fija $k \ge 1$ porque con $k = 0$ el caso base nunca se cumple y, al llegar al vector vacío, `ts.tail` lanza `empty.tail`.

**La pila de `fragmentos`.** Escribí `fragmentos` como recursión lineal porque queda igual a la definición matemática (el primer fragmento más los fragmentos del resto) y porque el enunciado pide resolverla de forma recursiva. Su costo es que no es de cola: cuando vuelve la llamada todavía falta hacer `+:`, así que la pila crece con el tamaño del documento, a $t - k + 2$ llamados. Con los documentos del proyecto, de hasta 1000 palabras, no es un problema. Pero lo probé con un documento de una sola palabra repetida y $k = 3$: con 4000 palabras funcionó y con 5000 lanzó `StackOverflowError` con la pila por defecto de la JVM (1 MB). El valor exacto depende de la JVM y del computador, pero muestra que la recursión lineal tiene un límite real. Una versión de cola, con un acumulador, no tendría ese límite, a cambio de una definición menos directa y de una prueba de corrección con un invariante más.

**Dos tipos de recursión, dos pilas distintas.** `similitudesPar` es una recursión en árbol: cada llamado hace dos llamadas, y como parte el vector por la mitad, su profundidad crece con el logaritmo del número de parejas y no con el número de parejas. Por eso su pila es corta aunque el trabajo sea grande, y por eso no tiene el problema de `fragmentos`. Además, `parallel` reparte las dos ramas, así que cada hilo ve solo una de ellas en su pila.

**Lo que resultó distinto de lo que pensaba.** Creía que `toSet` e `intersect` eran funciones de alto orden, y al revisar el informe de procesos vi que no: una función es de alto orden si recibe otra función como argumento, y esas dos solo reciben datos. Las que sí lo son en mi parte son `map`, `filter`, `flatMap` y `foldLeft`, y `parallel`, que recibe sus dos trabajos como argumentos por nombre. Aprendí a no confundir "usa una operación de colecciones" con "es de alto orden". También aprendí que el resultado de `similitudesPar` no depende de qué hilo termine primero: como las dos mitades solo leen datos inmutables y el resultado se pega siempre como `mIzq ++ mDer`, la versión paralela devuelve exactamente lo mismo que la secuencial, y eso es lo que permite probarla comparando contra `similitudes` sin que las pruebas sean inestables. Del `corte` aprendí que no hay un valor correcto de antemano: depende de la máquina y de cuánto cuesta comparar una pareja, así que en `Paralelizacion.md` se reporta la curva completa y no un solo número.

**Límites y lo que quedó sin resolver.** `huellasPar` parte el corpus una sola vez, así que reparte el trabajo en a lo sumo 2 tareas sin importar cuántos núcleos tenga la máquina, y eso baja el techo que da la ley de Amdahl. Si volviera a empezar la haría recursiva, con un tamaño mínimo por debajo del cual no se parte, como hace `similitudesPar` y como hace `construir` en la parte B. Además, esta solución compara todas las parejas, y su número crece con el cuadrado de $n$ ($\binom{n}{2}$), así que con un corpus de miles de documentos solo sirve si se descartan parejas, que es lo que hace el índice invertido de la parte B. Y `fusionar` une dos índices pero no corrige posiciones: quien la use con dos mitades de un corpus tiene que desplazar antes los números de documento de la mitad derecha, y los tipos no lo avisan, un cuidado que en la parte B fue lo que más costó. Queda sin explorar si vale la pena paralelizar `parejas`, que aquí se dejó secuencial porque su costo es pequeño frente al de `similitudes`, y si se puede repartir el trabajo dentro de un solo documento.
## Parte B: índice invertido y detectores

**Un error que los tipos no ven y que las pruebas de contrato no alcanzan.**
En `indiceInvertidoPar`, la mitad derecha se indexa sobre un vector que
empieza en cero, y si no se corrige, el índice sigue siendo un
`Map[Fragmento, Set[Int]]` perfectamente bien tipado, solo que con números de
documento equivocados. Lo que aprendí es que ese error no aparece con los
ejemplos del enunciado: con tres o cuatro documentos y `base = 16`, el
corpus entero se resuelve en una sola hoja, sin partirse ni una vez, y el
código del desplazamiento nunca se ejecuta con un valor distinto de cero. Para
verlo hicieron falta pruebas con más documentos que la base, y sobre todo
alrededor de ella (15, 16 y 17), y comparar contra la versión secuencial en
cada una. También aprendí a elegir dónde corregir: desplazar una sola vez, en
las hojas, hace que `fusionar` no tenga que saber nada de posiciones, y que la
demostración por inducción tenga un invariante simple ("el índice de un rango
usa las posiciones de ese rango en `hs`") en lugar de tener que seguir una
suma que se acumula por niveles.

**Lo que resultó distinto de lo esperado.** Paralelizar no siempre acelera. La
solución directa paralela llegó a un speedup de 5.72 con 200 documentos y 5.23 con 400, pero
la solución con índice paralela fue más lenta que la secuencial con 50, 100 y
200 documentos, y con 400 quedó prácticamente igual (1.0 %). La causa principal está en
`indiceInvertidoPar`, que tardó 264.01 ms frente a 106.23 ms de la versión
secuencial: construir las mitades a la vez no compensa el costo de desplazar y
fusionar mapas grandes. También me sorprendió que, con 400 documentos, la
directa paralela y el índice paralelo quedaran empatados (372.0 ms los dos), aunque el
índice hace unas 11 veces menos comparaciones. Aprendí que hay que medir cada etapa antes de decidir qué
paralelizar. Otra cosa que hay que cuidar al argumentar es que la equivalencia
entre las dos soluciones exige un umbral estrictamente positivo: con umbral
cero, la directa devuelve parejas de similitud cero que el índice nunca ve.
Que "una pareja no candidata tiene Jaccard 0" sea cierto no basta, hay que
mirar también qué hace el filtro con ese cero.

**Límites y lo que quedó sin resolver.** El índice paga cuando casi todas las
parejas se descartan, y eso depende de $v$ y $k$: con vocabulario y fragmentos
chicos, la mayoría de las parejas comparten algo, la supervivencia se acerca a
100 % y el índice solo añade el costo de construirlo. Además,
`parejasCandidatas` genera todas las parejas de cada conjunto del índice, así
que un fragmento que aparece en $s$ documentos cuesta $s^2$ antes de quitar
repetidos, y en un corpus grande con fragmentos muy comunes esa etapa, que
sigue siendo secuencial, sería el cuello de botella antes que el cálculo de
Jaccard. Para pasar de ahí habría que dejar de generar parejas por fragmento
común, por ejemplo ignorando los que aparecen en demasiados documentos, pero
eso cambia el resultado y la equivalencia con la solución directa dejaría de
valer. Queda sin resolver si existe una forma de construir el índice en
paralelo, con funciones puras y sin estado mutable, cuya fusión no sea
proporcional a todo el índice. También queda sin explorar el efecto de `base`
en `indiceInvertidoPar`, que se fijó en 16 y no se barrió como se hizo con el
corte.
