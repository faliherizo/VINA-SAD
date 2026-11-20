package ca.vinaitsolution.telesoin.application.intervention;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Duration;

/**
 * Au-delà de quel délai entre l'intervention et sa consignation une note est signalée tardive
 * (Devis 4.6; ADR-0039).
 *
 * <p>Un paramètre de l'établissement, non une constante : aucune règle de tenue de dossier transmise
 * ne fixe ce délai pour le SAD, et la plateforme n'en invente pas. Le défaut, une journée, est une
 * valeur de produit : une note consignée le lendemain de l'intervention ou plus tard se lit autrement
 * qu'une note écrite au retour de la visite. L'établissement le règle selon ses propres règles de
 * tenue de dossier (question à l'organisme).
 */
@FunctionalInterface
public interface SeuilDeNoteTardive {

    /** Module qui déclare le paramètre : celui du dossier de santé, où vivent les notes. */
    String MODULE = "dossier-sante";

    /** Clé du paramètre entier de l'établissement, en minutes. */
    String PARAMETRE = "noteTardiveApresMinutes";

    /** Défaut de produit, à justifier par l'établissement : 24 heures. */
    long DEFAUT_MINUTES = 1_440;

    Duration seuil(IdentifiantEtablissement etablissement);

    /** Le seuil lu dans les paramètres de l'établissement, à la date du jour de son calendrier. */
    static SeuilDeNoteTardive selon(ParametresDEtablissement parametres) {
        return etablissement -> Duration.ofMinutes(parametres.enVigueur(etablissement, MODULE).entier(PARAMETRE));
    }

    /** Le défaut de produit, pour un cas d'utilisation construit sans paramètres. */
    static SeuilDeNoteTardive parDefaut() {
        return etablissement -> Duration.ofMinutes(DEFAUT_MINUTES);
    }
}
