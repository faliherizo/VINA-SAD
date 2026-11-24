package ca.vinaitsolution.telesoin.infrastructure.cloisonnement;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Déclare qu'un point d'entrée travaille hors du cloisonnement par établissement de la base, et pourquoi
 * (critère 13.9, ADR-0090).
 *
 * <p>Posée sur la méthode d'un composant Spring : tâche planifiée, ouverture de session, amorçage. Le contournement
 * dure le temps de l'appel, est consigné au journal technique, et chaque cas d'utilisation appelé pour un
 * établissement s'y restreint de nouveau ({@link AspectDuCloisonnement}).
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface HorsCloisonnement {

    MotifDeContournement value();
}
