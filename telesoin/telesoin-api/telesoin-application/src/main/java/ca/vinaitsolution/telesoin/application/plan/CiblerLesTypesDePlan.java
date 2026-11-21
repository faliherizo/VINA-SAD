package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueCiblage;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueCiblages;
import ca.vinaitsolution.telesoin.application.questionnaire.DimensionsDeCiblage;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plan.CiblageDuTypeDePlan;
import ca.vinaitsolution.telesoin.domain.plan.DepotCiblagesDesTypesDePlan;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Cibler les types de plan (critère 4.9 du Devis, ADR-0056) : à quelles professions, quels rôles, services,
 * programmes, territoires et contextes d'intervention chaque type est proposé à la création d'un plan — la
 * règle d'applicabilité des formulaires enrichis (ADR-0032), avec les mêmes codes vérifiés.
 *
 * <p>Configuration de l'établissement, sans usager. Un ciblage se redéfinit en ajout seul; un ciblage vide
 * rend le type de nouveau proposé à tous.
 */
public class CiblerLesTypesDePlan {

    static final String PERMISSION = "dossier-sante.plans.configurer";

    private final DepotCiblagesDesTypesDePlan depot;
    private final ConsulterLesReferentiels referentiels;
    private final DimensionsDeCiblage dimensions;
    private final Clock horloge;

    public CiblerLesTypesDePlan(DepotCiblagesDesTypesDePlan depot, ConsulterLesReferentiels referentiels,
                                DimensionsDeCiblage dimensions, Clock horloge) {
        this.depot = depot;
        this.referentiels = referentiels;
        this.dimensions = dimensions;
        this.horloge = horloge;
    }

    /** Chaque type de plan avec son ciblage — vide s'il est proposé à tous —, et les valeurs offertes. */
    public VueCiblages ciblages(ContexteAutorisation contexte) {
        exigerLaPermission(contexte);
        Map<IdentifiantValeur, CiblageDuTypeDePlan> definis = depot.enVigueur(contexte.etablissement()).stream()
                .collect(Collectors.toMap(CiblageDuTypeDePlan::type, Function.identity(), (premier, second) -> second));
        List<VueCiblage> types = referentiels.referentiel(contexte.etablissement(), TypeDePlan.REFERENTIEL).valeurs()
                .stream()
                .map(valeur -> vue(valeur, definis.getOrDefault(valeur.id(),
                        CiblageDuTypeDePlan.universel(contexte.etablissement(), valeur.id()))))
                .toList();
        return new VueCiblages(dimensions.offertes(contexte), types);
    }

    /** Cible un type de plan actif, par une définition nouvelle qui remplace la précédente. */
    @Journalise(ActeJournalise.CIBLER_UN_TYPE_DE_PLAN)
    public VueCiblage cibler(ContexteAutorisation contexte, UUID type, Applicabilite applicabilite) {
        exigerLaPermission(contexte);
        ValeurDeReferentiel valeur = referentiels.exigerActive(contexte.etablissement(), TypeDePlan.REFERENTIEL, type);
        dimensions.exigerConnues(contexte, applicabilite);
        CiblageDuTypeDePlan ciblage = new CiblageDuTypeDePlan(contexte.etablissement(), valeur.id(), applicabilite,
                Optional.of(new SignatureDeVersion(contexte.identifiantUtilisateur(), horloge.instant())));
        depot.definir(ciblage);
        return vue(valeur, ciblage);
    }

    private static VueCiblage vue(ValeurDeReferentiel valeur, CiblageDuTypeDePlan ciblage) {
        return new VueCiblage(valeur.id().valeur().toString(), valeur.libelles().francais(), valeur.active(),
                ciblage.applicabilite().dimensions(),
                ciblage.definition().map(SignatureDeVersion::par).orElse(null),
                ciblage.definition().map(SignatureDeVersion::le).orElse(null));
    }

    private static void exigerLaPermission(ContexteAutorisation contexte) {
        contexte.exigerPermission(PERMISSION, Role.ROLE_TS_PILOTAGE);
    }
}
