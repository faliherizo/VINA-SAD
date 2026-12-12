package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.plan.VuesDesGabarits.VueActivation;
import ca.vinaitsolution.telesoin.application.plan.VuesDesGabarits.VueApercuDuGabarit;
import ca.vinaitsolution.telesoin.application.plan.VuesDesGabarits.VueGabarit;
import ca.vinaitsolution.telesoin.application.plan.VuesDesGabarits.VueGabaritsDePlan;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plan.ActivationDeGabarit;
import ca.vinaitsolution.telesoin.domain.plan.DepotGabaritsDePlan;
import ca.vinaitsolution.telesoin.domain.plan.GabaritDePlan;
import ca.vinaitsolution.telesoin.domain.plan.ReferenceDeGabarit;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Administrer les gabarits de plan (critère 4.2 du Devis, point ambigu 4.2, ADR-0142) : importer une définition —
 * après l'avoir relue en aperçu —, lire les versions, et activer une version pour un type de plan.
 *
 * <p>Configuration de l'établissement, sans usager, sous la permission de configurer les plans
 * ({@code dossier-sante.plans.configurer}), comme le ciblage des types. Rien n'est semé : un gabarit n'existe dans
 * l'établissement que parce que quelqu'un l'y a importé, et ne s'applique que parce que quelqu'un l'a activé.
 */
public class AdministrerLesGabaritsDePlan {

    private final DepotGabaritsDePlan depot;
    private final ConsulterLesReferentiels referentiels;
    private final Supplier<UUID> identifiants;
    private final Clock horloge;

    public AdministrerLesGabaritsDePlan(DepotGabaritsDePlan depot, ConsulterLesReferentiels referentiels,
                                        Supplier<UUID> identifiants, Clock horloge) {
        this.depot = depot;
        this.referentiels = referentiels;
        this.identifiants = identifiants;
        this.horloge = horloge;
    }

    /** Toutes les versions de tous les gabarits, et le gabarit que chaque type suit. */
    public VueGabaritsDePlan gabarits(ContexteAutorisation contexte) {
        exigerLaPermission(contexte);
        Referentiel types = referentiels.referentiel(contexte.etablissement(), TypeDePlan.REFERENTIEL);
        List<VueActivation> activations = depot.activations(contexte.etablissement()).stream()
                .map(activation -> vue(types.valeur(activation.type()), activation)).toList();
        return new VueGabaritsDePlan(depot.versions(contexte.etablissement()).stream().map(VueGabarit::de).toList(),
                activations);
    }

    /**
     * Le gabarit tel que l'import l'enregistrerait, vérifié comme à l'import, sans rien écrire : l'organisme relit la
     * structure avant de l'adopter.
     */
    public VueApercuDuGabarit apercu(ContexteAutorisation contexte, String code, GabaritDePlan.Definition definition) {
        exigerLaPermission(contexte);
        Optional<GabaritDePlan> precedent = precedent(contexte, code);
        return new VueApercuDuGabarit(VueGabarit.de(gabarit(contexte, code, definition, precedent)),
                precedent.map(GabaritDePlan::version).orElse(null));
    }

    /** Ajoute une version du gabarit — la première, ou la suivante; elle ne s'applique à aucun type d'elle-même. */
    @Journalise(ActeJournalise.IMPORTER_UN_GABARIT_DE_PLAN)
    public VueGabarit importer(ContexteAutorisation contexte, String code, GabaritDePlan.Definition definition) {
        exigerLaPermission(contexte);
        GabaritDePlan gabarit = gabarit(contexte, code, definition, precedent(contexte, code));
        depot.definir(gabarit);
        return VueGabarit.de(gabarit);
    }

    /**
     * Fait suivre à un type de plan actif une version précise d'un gabarit, ou aucune ({@code gabarit} vide) : les
     * plans qui s'ouvriront la suivront; ceux qui existent gardent la leur.
     */
    @Journalise(ActeJournalise.ACTIVER_UN_GABARIT_DE_PLAN)
    public VueActivation activer(ContexteAutorisation contexte, UUID type, Optional<ReferenceDeGabarit> gabarit) {
        exigerLaPermission(contexte);
        ValeurDeReferentiel valeur = referentiels.exigerActive(contexte.etablissement(), TypeDePlan.REFERENTIEL, type);
        gabarit.filter(reference -> depot.version(contexte.etablissement(), reference).isEmpty())
                .ifPresent(inconnu -> {
                    throw new RessourceIntrouvable("refus.application.plan.gabarit-version-introuvable",
                            "Le gabarit « {{code}} » n'a pas de version {{version}} dans votre établissement : "
                            + "importez-le avant de l'activer.", ParametreDeRefus.texte("code", inconnu.code()),
                            ParametreDeRefus.nombre("version", inconnu.version()));
                });
        ActivationDeGabarit activation = new ActivationDeGabarit(contexte.etablissement(), valeur.id(), gabarit,
                signature(contexte));
        depot.activer(activation);
        return vue(valeur, activation);
    }

    private Optional<GabaritDePlan> precedent(ContexteAutorisation contexte, String code) {
        return depot.enVigueur(contexte.etablissement(), code);
    }

    private GabaritDePlan gabarit(ContexteAutorisation contexte, String code, GabaritDePlan.Definition definition,
                                  Optional<GabaritDePlan> precedent) {
        return GabaritDePlan.definir(identifiants.get(), contexte.etablissement(), code, definition, precedent,
                signature(contexte));
    }

    private SignatureDeVersion signature(ContexteAutorisation contexte) {
        return new SignatureDeVersion(contexte.identifiantUtilisateur(), horloge.instant());
    }

    private static VueActivation vue(ValeurDeReferentiel type, ActivationDeGabarit activation) {
        return new VueActivation(type.id().valeur().toString(), type.libelles().francais(),
                activation.gabarit().map(ReferenceDeGabarit::code).orElse(null),
                activation.gabarit().map(ReferenceDeGabarit::version).orElse(null), activation.definition().par(),
                activation.definition().le());
    }

    private static void exigerLaPermission(ContexteAutorisation contexte) {
        contexte.exigerPermission(CiblerLesTypesDePlan.PERMISSION, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
    }
}
