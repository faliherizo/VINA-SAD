package ca.vinaitsolution.telesoin.application.journal;

import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marque un cas d'utilisation comme acte traçable (section 17.3 de l'avis).
 *
 * <p>Annotation <strong>propre au projet</strong>, sans dépendance à un cadre technique : la couche
 * application reste un ensemble de classes ordinaires, et la règle d'architecture qui le vérifie
 * demeure satisfaite. C'est l'infrastructure qui l'interprète.
 *
 * <p>Elle est posée sur le cas d'utilisation et non sur le contrôleur (décision AD-11) : un acte
 * déclenché par l'ordonnanceur ou par un futur client mobile est ainsi tracé de la même façon.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface Journalise {

    ActeJournalise value();
}
