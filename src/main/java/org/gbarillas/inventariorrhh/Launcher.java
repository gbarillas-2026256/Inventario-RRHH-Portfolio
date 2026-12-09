package org.gbarillas.inventariorrhh;

/**
 * Clase lanzadora que NO extiende Application.
 *
 * ¿Por qué existe esta clase?
 * Desde Java 11, si ejecutás directamente una clase que extiende
 * javafx.application.Application, Java revisa los módulos de JavaFX
 * ANTES de arrancar y da error:
 *   "Error: JavaFX runtime components are missing"
 *
 * La solución oficial es tener un "launcher" separado que solo llama
 * al main de la Application. Como esta clase NO extiende Application,
 * Java no hace esa verificación prematura.
 *
 * En NetBeans: clic derecho sobre ESTE archivo → Run File
 * O configurar como Main Class en las propiedades del proyecto.
 */
public class Launcher {

    public static void main(String[] args) {
        InventarioRrhh.main(args);
    }
}
