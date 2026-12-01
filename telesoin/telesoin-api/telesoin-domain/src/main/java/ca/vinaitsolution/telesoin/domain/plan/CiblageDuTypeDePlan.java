package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.List;
import java.util.Optional;

/**
 * À qui un type de plan est proposé à la création (critère 4.9 du Devis, ADR-0056) : la même règle
 * d'applicabilité que les formulaires enrichis (ADR-0032) — profession, rôle, service, programme,
 * territoire et contexte d'intervention —, posée sur une valeur du référentiel « type-de-plan ».
 *
 * <p>Règle de <strong>pertinence</strong>, non d'autorisation : qui peut rédiger un type de plan relève
 * de la règle de consignation de ce type (critère 4.1). Un type sans ciblage s'applique partout, comme
 * avant ce lot.
 *
 * <p>Un ciblage se redéfinit par une nouvelle définition, en ajout seul; la plus récente fait foi.
 *
 * @param definition qui l'a défini, et quand; absente pour le ciblage par défaut
 */
public record CiblageDuTypeDePlan(IdentifiantEtablissement etablissement, IdentifiantValeur type,
                                  Applicabilite applicabilite, Optional<SignatureDeVersion> definition) {

    public CiblageDuTypeDePlan {
        if (etablissement == null || type == null) {
            throw new RegleMetierViolee("refus.domaine.plan.ciblage-designe-son-etablissement-son-type-plan",
                    "Un ciblage désigne son établissement et son type de plan.");
        }
        applicabilite = applicabilite == null ? Applicabilite.UNIVERSELLE : applicabilite;
        definition = definition == null ? Optional.empty() : definition;
    }

    /** Le ciblage d'un type que l'établissement n'a pas ciblé : proposé à tous. */
    public static CiblageDuTypeDePlan universel(IdentifiantEtablissement etablissement, IdentifiantValeur type) {
        return new CiblageDuTypeDePlan(etablissement, type, Applicabilite.UNIVERSELLE, Optional.empty());
    }

    public boolean estParDefaut() {
        return definition.isEmpty();
    }

    /** Pourquoi ce type n'est pas proposé dans cette situation; vide s'il l'est. */
    public List<String> motifsDeNonApplicabilite(SituationDeSaisie situation) {
        return applicabilite.motifsDeNonApplicabilite(situation);
    }

    /** Refuse la création d'un plan de ce type dans une situation qu'il ne vise pas. */
    public void exigerApplicableA(SituationDeSaisie situation) {
        List<String> motifs = motifsDeNonApplicabilite(situation);
        if (!motifs.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.plan.type-non-propose-dans-cette-situation",
                    "Ce type de plan n'est pas proposé dans cette situation ({{motifs}}).",
                    ParametreDeRefus.texte("motifs", String.join("; ", motifs)));
        }
    }
}
