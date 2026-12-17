# Conclusiones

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
solución directa paralela llegó a un speedup de 6.06 con 400 documentos, pero
la solución con índice paralela fue más lenta que la secuencial en todos los
tamaños medidos. La causa principal está en `indiceInvertidoPar`, que tardó
88.47 ms frente a 41.70 ms de la versión secuencial: construir las mitades a la
vez no compensa el costo de desplazar y fusionar mapas grandes. También me
sorprendió que, con 400 documentos, la directa paralela (113.2 ms) le ganara al
índice paralelo (149.2 ms), aunque el índice hace unas 26 veces menos
comparaciones. Aprendí que hay que medir cada etapa antes de decidir qué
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
