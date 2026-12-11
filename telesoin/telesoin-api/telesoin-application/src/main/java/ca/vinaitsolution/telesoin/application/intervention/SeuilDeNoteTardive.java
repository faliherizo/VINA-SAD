package ca.vinaitsolution.telesoin.application.intervention;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.usager.ParametresAuLieu;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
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

    /**
     * Le seuil qui vaut pour les notes de cet usager : celui de son territoire de résidence (US-613, ADR-0214). Sans
     * lecture par lieu, celui de l'établissement.
     */
    default Duration seuil(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return seuil(contexte.etablissement());
    }

    /** Le seuil lu dans les paramètres de l'établissement, à la date du jour de son calendrier. */
    static SeuilDeNoteTardive selon(ParametresDEtablissement parametres) {
        return etablissement -> Duration.ofMinutes(parametres.enVigueur(etablissement, MODULE).entier(PARAMETRE));
    }

    /**
     * Le seuil lu au territoire de résidence de l'usager, puis à l'établissement (US-613, ADR-0214) : un territoire
     * dont les règles de tenue de dossier diffèrent fixe le sien.
     */
    static SeuilDeNoteTardive desLieux(ParametresAuLieu lieux) {
        return new SeuilDeNoteTardive() {
            @Override
            public Duration seuil(IdentifiantEtablissement etablissement) {
                return Duration.ofMinutes(lieux.deLEtablissement(etablissement, MODULE).entier(PARAMETRE));
            }

            @Override
            public Duration seuil(ContexteAutorisation contexte, IdentifiantUsager usager) {
                return Duration.ofMinutes(lieux.deLUsager(contexte, MODULE, usager).entier(PARAMETRE));
            }
        };
    }

    /** Le défaut de produit, pour un cas d'utilisation construit sans paramètres. */
    static SeuilDeNoteTardive parDefaut() {
        return etablissement -> Duration.ofMinutes(DEFAUT_MINUTES);
    }
}
