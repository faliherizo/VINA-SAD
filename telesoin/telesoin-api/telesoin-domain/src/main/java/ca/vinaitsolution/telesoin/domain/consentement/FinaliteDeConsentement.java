package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.Arrays;
import java.util.Optional;

/**
 * Une finalité à laquelle l'usager consent ou non (critère 16.18 du Devis, ADR-0028), lue dans le
 * référentiel {@link #REFERENTIEL} de l'établissement.
 *
 * <p>Le code ne lit jamais le code de la valeur (ADR-0004) : deux attributs portent tout ce qu'il en
 * décide. {@link #ATTRIBUT_TRAITEMENT} rattache la finalité à un traitement que le code sait vérifier;
 * {@link #ATTRIBUT_CONSENTEMENT_EXIGE} dit si ce traitement est refusé tant qu'aucun accord n'est
 * consigné (refus par défaut), ou seulement après un refus ou une révocation (opposition).
 */
public record FinaliteDeConsentement(IdentifiantValeur id, String libelle, boolean estActive,
                                     Optional<TraitementSoumisAuConsentement> traitement,
                                     boolean consentementExige) {

    /** Référentiel des finalités, administré par l'établissement (module « usager »). */
    public static final String REFERENTIEL = "finalite-de-consentement";

    /** Référentiel des moyens par lesquels un consentement est recueilli (module « usager »). */
    public static final String REFERENTIEL_DU_MOYEN = "moyen-de-recueil-du-consentement";

    /** Attribut « choix » : le traitement que la finalité gouverne, ou {@link #AUCUN_TRAITEMENT}. */
    public static final String ATTRIBUT_TRAITEMENT = "traitementConcerne";

    /** La finalité se consigne et se prouve, mais ne gouverne aucun traitement codé. Défaut. */
    public static final String AUCUN_TRAITEMENT = "AUCUN";

    /**
     * Attribut booléen : vrai, le traitement est refusé tant qu'aucun accord n'est consigné. Son
     * défaut est vrai : une finalité créée sans se prononcer ne prête pas à l'usager un consentement
     * qu'il n'a pas donné.
     */
    public static final String ATTRIBUT_CONSENTEMENT_EXIGE = "consentementExige";

    /** Les valeurs de l'attribut {@link #ATTRIBUT_TRAITEMENT}, défaut en tête. */
    public static String[] choixDeTraitement() {
        String[] choix = new String[TraitementSoumisAuConsentement.values().length + 1];
        choix[0] = AUCUN_TRAITEMENT;
        Arrays.stream(TraitementSoumisAuConsentement.values())
                .forEach(traitement -> choix[traitement.ordinal() + 1] = traitement.name());
        return choix;
    }

    /** Lecture d'une valeur du référentiel {@link #REFERENTIEL}, libellé français. */
    public static FinaliteDeConsentement depuis(ValeurDeReferentiel valeur) {
        Optional<TraitementSoumisAuConsentement> traitement = valeur.attribut(ATTRIBUT_TRAITEMENT)
                .filter(choisi -> !AUCUN_TRAITEMENT.equals(choisi))
                .map(TraitementSoumisAuConsentement::valueOf);
        boolean exige = valeur.attribut(ATTRIBUT_CONSENTEMENT_EXIGE).map(Boolean::parseBoolean).orElse(true);
        return new FinaliteDeConsentement(valeur.id(), valeur.libelles().francais(), valeur.active(),
                traitement, exige);
    }

    /** Vrai si cette finalité, active, gouverne ce traitement. */
    public boolean gouverne(TraitementSoumisAuConsentement vise) {
        return estActive && traitement.filter(vise::equals).isPresent();
    }

    /**
     * Ce que cette finalité dit du traitement, l'usager étant dans cet état.
     *
     * <p>Un accord admet, un refus ou une révocation refusent toujours. Sans rien de consigné, la
     * finalité décide : refus par défaut si elle exige le consentement, admis sinon — l'usager garde
     * alors la possibilité de s'opposer, et son opposition produit son effet au traitement suivant.
     */
    public VerdictDeConsentement juger(EtatDuConsentement etat, TraitementSoumisAuConsentement vise) {
        if (admet(etat)) {
            return VerdictDeConsentement.admis();
        }
        ParametreDeRefus finalite = ParametreDeRefus.texte("finalite", libelle);
        ParametreDeRefus traitement = ParametreDeRefus.texte("traitement", vise.enClair());
        if (etat == EtatDuConsentement.REFUSE) {
            return VerdictDeConsentement.refuse(MotifDeRefus.de("refus.domaine.consentement.finalite-refusee",
                    "L'usager a refusé de consentir à la finalité « {{finalite}} », qui encadre {{traitement}} : le "
                            + "traitement est refusé.", finalite, traitement));
        }
        if (etat == EtatDuConsentement.REVOQUE) {
            return VerdictDeConsentement.refuse(MotifDeRefus.de("refus.domaine.consentement.finalite-revoquee",
                    "L'usager a révoqué son consentement à la finalité « {{finalite}} », qui encadre {{traitement}} : "
                            + "le traitement est refusé depuis.", finalite, traitement));
        }
        return VerdictDeConsentement.refuse(MotifDeRefus.de("refus.domaine.consentement.finalite-sans-consentement",
                "La finalité « {{finalite}} », qui encadre {{traitement}}, exige le consentement de l'usager, et aucun "
                        + "n'est consigné : recueillez-le avant de poursuivre.", finalite, traitement));
    }

    /** Vrai si l'usager, dans cet état, laisse agir le traitement que cette finalité gouverne. */
    public boolean admet(EtatDuConsentement etat) {
        return etat == EtatDuConsentement.ACCORDE || etat == EtatDuConsentement.NON_DECLARE && !consentementExige;
    }
}
