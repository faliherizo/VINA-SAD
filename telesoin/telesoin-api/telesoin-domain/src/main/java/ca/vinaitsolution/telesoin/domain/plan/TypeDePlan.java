package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.List;
import java.util.Optional;

/**
 * Un type de plan (PTI, plan de soins, PI, PII, PSI…), lu dans le référentiel {@link #REFERENTIEL}
 * de l'établissement (critère 4.2 du Devis, ADR-0030).
 *
 * <p>Le code ne lit jamais le code de la valeur (ADR-0004) : trois attributs portent ce qu'il en
 * décide. Un plan <em>interdisciplinaire</em> nomme un responsable pour chaque élément actif — la
 * coordination entre disciplines est sa raison d'être. Seul un plan <em>intersectoriel</em> engage des
 * partenaires hors de l'établissement. La <em>profession responsable</em>, code d'une valeur du
 * référentiel des professions, se montre avec le plan; elle n'ouvre ni ne ferme aucun droit, les
 * champs d'exercice relevant du critère 4.1.
 */
public record TypeDePlan(IdentifiantValeur id, String libelle, boolean estActif, Caracteres caracteres) {

    /** Référentiel des types de plan, administré par l'établissement (module « dossier-sante »). */
    public static final String REFERENTIEL = "type-de-plan";

    /** Attribut booléen : chaque élément actif nomme au moins un responsable. Défaut : faux. */
    public static final String ATTRIBUT_INTERDISCIPLINAIRE = "interdisciplinaire";

    /** Attribut booléen : le plan peut engager des partenaires hors de l'établissement. Défaut : faux. */
    public static final String ATTRIBUT_INTERSECTORIEL = "intersectoriel";

    /** Attribut texte facultatif : code de la profession qui répond du plan (référentiel « profession »). */
    public static final String ATTRIBUT_PROFESSION_RESPONSABLE = "professionResponsable";

    /** Ce que les attributs du type décident. */
    public record Caracteres(boolean estInterdisciplinaire, boolean estIntersectoriel,
                             Optional<String> professionResponsable) {
    }

    /** Lecture d'une valeur du référentiel {@link #REFERENTIEL}, libellé français. */
    public static TypeDePlan depuis(ValeurDeReferentiel valeur) {
        Optional<String> profession = valeur.attribut(ATTRIBUT_PROFESSION_RESPONSABLE)
                .map(String::strip).filter(code -> !code.isEmpty());
        return new TypeDePlan(valeur.id(), valeur.libelles().francais(), valeur.active(),
                new Caracteres(valeur.attributVrai(ATTRIBUT_INTERDISCIPLINAIRE),
                        valeur.attributVrai(ATTRIBUT_INTERSECTORIEL), profession));
    }

    /** Refuse un contenu que ce type de plan n'admet pas, en disant quelle règle et pourquoi. */
    public void exigerConforme(List<ElementDuPlan> elements) {
        if (!caracteres.estIntersectoriel() && elements.stream().anyMatch(ElementDuPlan::engageUnPartenaire)) {
            throw new RegleMetierViolee("refus.domaine.plan.engage-partenaire-hors-etablissement-seul-plan-intersectoriel",
                    "Un {{libelle}} n'engage pas de partenaire hors de l'établissement : seul un plan intersectoriel (PSI, par exemple) le fait. Nommez un intervenant ou une équipe.",
                    ParametreDeRefus.texte("libelle", String.valueOf(libelle)));
        }
        if (caracteres.estInterdisciplinaire() && elements.stream()
                .anyMatch(element -> element.etat() == EtatDeLElement.ACTIF && element.responsables().isEmpty())) {
            throw new RegleMetierViolee("refus.domaine.plan.interdisciplinaire-chaque-element-actif-nomme-qui-porte",
                    "Un {{libelle}} est interdisciplinaire : chaque élément actif nomme qui le porte.",
                    ParametreDeRefus.texte("libelle", String.valueOf(libelle)));
        }
    }
}
