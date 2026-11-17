package ca.vinaitsolution.telesoin.application.journal;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Désigne, sur un acte {@link Journalise} de l'exploitation, le paramètre qui porte le code de
 * l'établissement sur lequel il agit (DYN-SA-09).
 *
 * <p>L'acte réussi est alors versé <em>aussi</em> au journal de cet établissement, avec sa
 * provenance : l'établissement voit ce que la plateforme a fait chez lui — activer un module, en
 * régler un, y ouvrir un compte d'administration — sans rien voir de ce qu'elle fait ailleurs. Le
 * paramètre est désigné explicitement, et non deviné parmi les chaînes reçues : se tromper
 * d'établissement verserait une trace chez un tiers, ce que le cloisonnement interdit.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface EtablissementVise {
}
