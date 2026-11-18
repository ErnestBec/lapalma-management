package com.lapalma.management;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;


@Testcontainers 
public class SqlJoinsLearningTest {
    
    @Container 
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Test 
    void shouldCompareInnerJoinAndLeftJoin() throws Exception {

        //Uso de try-with-resources, permite cerrar conexiones, sentencias y resultados automaticámente, incluso si ocurre un error.
        try(
            Connection connection = DriverManager.getConnection(
                postgres.getJdbcUrl(),
                postgres.getUsername(),
                postgres.getPassword()
            );
            Statement statement = connection.createStatement()
        ){

              // PASO 1: crear las tablas didácticas
            statement.execute("""
                CREATE TABLE categoria_join_lab (
                    id INTEGER PRIMARY KEY,
                    nombre VARCHAR(100) NOT NULL
                )
                """);

            statement.execute("""
                CREATE TABLE producto_join_lab (
                    id INTEGER PRIMARY KEY,
                    nombre VARCHAR(100) NOT NULL,
                    categoria_id INTEGER NOT NULL
                        REFERENCES categoria_join_lab(id)
                )
                """);

            // PASO 2: insertar categorías
            statement.executeUpdate("""
                INSERT INTO categoria_join_lab (id, nombre)
                VALUES
                    (1, 'Limpieza'),
                    (2, 'Accesorios'),
                    (3, 'Automotriz')
                """);

            // PASO 3: insertar productos
            statement.executeUpdate("""
                INSERT INTO producto_join_lab
                    (id, nombre, categoria_id)
                VALUES
                    (1, 'Cloro', 1),
                    (2, 'Suavizante', 1),
                    (3, 'Escoba', 2)
                """);
            
            //Paso 4: INNER JOIN

            try(ResultSet result = statement.executeQuery("""
                SELECT 
                    c.nombre AS categoria,
                    p.nombre AS producto
                FROM categoria_join_lab p
                    ON c.id = p.categoria_id
                ORDER BY p.id
            """)){
                
                //Valida que exista otra fila disponible
                assertTrue(result.next());
                assertEquals("Limpieza", result.getString("categoria"));
                
                assertTrue(result.next());
                assertEquals("Cloro", result.getString("producto"));
                
                assertTrue(result.next());
                assertEquals("Suavizante", result.getString("producto"));

                assertTrue(result.next());
                assertEquals("Escoba", result.getString("producto"));

                //No hay más filas por lo que Automortiz no aparece
                assertFalse(result.next());

                
            }

            //Paso 5: LEFT JOIN
            try(ResultSet result = statement.executeQuery("""
                SELECT 
                    cnombre AS categoria,
                    p.nombre AS producto
                FROM categoria_join_lab p
                LEFT JOIN
                    ON c.id = p.categoria_id
                ORDER BY c.id, p.id
            """)){
                int filas = 0;
                boolean automotrizSinProducto = false;

                while (result.next()) {
                    filas++;

                    String categoria = result.getString("categoria");
                    String producto = result.getString("producto");

                    if("Automotriz".equals(categoria)){
                        assertNull(producto);
                        automotrizSinProducto = true;
                    }
                }

                assertEquals(4, filas);
                assertTrue(automotrizSinProducto);
            }

            try (ResultSet result = statement.executeQuery("""
            SELECT c.nombre
            FROM categoria_join_lab c
            LEFT JOIN producto_join_lab p
                ON c.id = p.categoria_id
            WHERE p.id IS NULL
            """)) {

            assertTrue(result.next());
            assertEquals("Automotriz", result.getString("nombre"));
            assertFalse(result.next());
        }
        }
    }
}
