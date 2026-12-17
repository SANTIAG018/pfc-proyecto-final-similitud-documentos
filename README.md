# Taller Matrices 3D

Archivos de estudio en C++ basico, pensados para reutilizar sin internet.

- `ejercicio1_cubiculos.cpp`
- `ejercicio2_parqueaderos.cpp`
- `ejercicio3_hospital.cpp`
- `ejercicio4_biblioteca.cpp`
- `ejercicio6_laboratorios.cpp`
- `ejercicio7_bodegas.cpp`
- `ejercicio8_centros_computo.cpp`

Patron que se repite:

1. Pedir cantidad principal en tiempo de ejecucion.
2. Reservar memoria con `new`.
3. Crear la matriz interna con dos niveles de `new`.
4. Recorrer con dos `for`: filas y columnas.
5. Liberar memoria con `delete[]` o `delete`.

Notas rapidas:

- `int *` sirve para arreglos de una dimension.
- `int **` sirve para matrices dinamicas.
- Un `struct` te ayuda a guardar varios datos juntos.
- `NULL` significa que no hay objeto en esa posicion.
- `0` suele usarse como libre y `1` como ocupado.

El ejercicio 5 del cine ya lo trabajaste aparte en tu proyecto de Code::Blocks.
