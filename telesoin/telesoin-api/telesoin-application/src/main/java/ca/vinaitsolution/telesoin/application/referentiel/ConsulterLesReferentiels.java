package ca.vinaitsolution.telesoin.application.referentiel;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Lecture des référentiels par les écrans de saisie et par les cas d'utilisation (US-203).
 *
 * <p>Ouverte à toute personne authentifiée de l'établissement : une liste de choix n'est pas une
 * donnée sensible. Elle suit en revanche les modules : le référentiel d'un module que
 * l'établissement n'a pas ne se lit pas.
 */
public class ConsulterLesReferentiels {

    private final ChargementDesReferentiels chargement;
    private final GardeDesModules garde;
    private final TraductionDesLibelles traduction;

    public ConsulterLesReferentiels(ChargementDesReferentiels chargement, GardeDesModules garde,
                                    TraductionDesLibelles traduction) {
        this.chargement = chargement;
        this.garde = garde;
        this.traduction = traduction;
    }

    /** Clés des types dont le module est offert à l'établissement — ceux dont un formulaire peut tirer ses options. */
    public List<String> typesOfferts(ContexteAutorisation contexte) {
        return chargement.catalogue().types(module -> garde.estActif(contexte, module)).stream()
                .map(TypeDeReferentiel::cle)
                .toList();
    }

    /** Les valeurs qu'une liste de saisie propose : actives, du parent choisi s'il y a lieu. */
    public List<VueValeur> options(ContexteAutorisation contexte, String type, UUID parent, String langue) {
        Referentiel referentiel = charger(contexte, type);
        return referentiel.proposees(Optional.ofNullable(parent).map(IdentifiantValeur::new)).stream()
                .map(valeur -> VueValeur.depuis(valeur, langue))
                .toList();
    }

    /**
     * Pour les cas d'utilisation : la valeur saisie doit être une valeur <em>active</em> de ce type,
     * dans l'établissement — une valeur désactivée reste lisible, elle ne se choisit plus.
     */
    public ValeurDeReferentiel exigerActive(IdentifiantEtablissement etablissement, String type, UUID id) {
        if (id == null) {
            // Le refus nomme la liste comme l'écran Référentiels, jamais par sa clé technique (« service-offert »).
            String nom = traduction.traduire("referentiel." + type + ".libelle").orElse(String.valueOf(type));
            throw new RegleMetierViolee("refus.application.referentiel.valeur-obligatoire",
                    "Une valeur de « {{type}} » est obligatoire.", ParametreDeRefus.texte("type", nom));
        }
        ValeurDeReferentiel valeur = chargement.charger(etablissement, type).valeur(new IdentifiantValeur(id));
        if (!valeur.active()) {
            throw new RegleMetierViolee("refus.application.referentiel.desactivee-peut-plus-etre-choisie",
                    "« {{valeur}} » est désactivée et ne peut plus être choisie.",
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur.libelles().francais())));
        }
        return valeur;
    }

    /**
     * Résolution en lot, pour une page de données : le référentiel est chargé une fois, non une
     * fois par ligne.
     */
    public java.util.function.Function<IdentifiantValeur, ValeurDeReferentiel> resolveur(
            IdentifiantEtablissement etablissement, String type) {
        Referentiel referentiel = chargement.charger(etablissement, type);
        return referentiel::valeur;
    }

    /**
     * Le référentiel entier, pour un cas d'utilisation qui choisit une valeur par attribut (ADR-0004)
     * en plus d'en résoudre — chargé une fois pour toute la requête.
     */
    public Referentiel referentiel(IdentifiantEtablissement etablissement, String type) {
        return chargement.charger(etablissement, type);
    }

    private Referentiel charger(ContexteAutorisation contexte, String type) {
        garde.exigerActif(contexte, chargement.catalogue().type(type).module());
        return chargement.charger(contexte.etablissement(), type);
    }
}
