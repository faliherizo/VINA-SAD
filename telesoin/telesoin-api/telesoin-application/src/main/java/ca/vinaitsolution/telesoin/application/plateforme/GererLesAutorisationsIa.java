package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.CategorieDeRenseignements;
import ca.vinaitsolution.telesoin.domain.plateforme.DecisionDeLOrganisme;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.EcritDeLOrganisme;
import ca.vinaitsolution.telesoin.domain.plateforme.NatureDeLaDecisionIa;
import ca.vinaitsolution.telesoin.domain.plateforme.PeriodeDeValidite;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriquesDeLAutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.TermesDeLAutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.TraceDeSaisie;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * FONC-S13 (Contrat 10.26, ADR-0016) — l'exploitation tient le registre des autorisations d'utiliser
 * l'IA de chaque établissement.
 *
 * <p>L'exploitation, non l'établissement : l'autorisation lie l'organisme public au fournisseur, et
 * c'est au fournisseur de vérifier qu'il la détient avant d'activer l'IA (ADR-0016, option 4 écartée).
 * Rien ne s'efface : une restriction ou un retrait s'ajoute, daté, sur l'écrit qui le fonde. Sa date
 * d'effet par défaut est l'aujourd'hui de l'établissement visé (DYN-05), non celui de l'exploitant.
 */
public class GererLesAutorisationsIa {

    private final DepotEtablissements etablissements;
    private final DepotAutorisationsIa depot;
    private final CalendrierDesEtablissements calendrier;
    private final Supplier<UUID> identifiants;

    public GererLesAutorisationsIa(DepotEtablissements etablissements, DepotAutorisationsIa depot,
                                   CalendrierDesEtablissements calendrier,
                                   Supplier<UUID> identifiants) {
        this.etablissements = etablissements;
        this.depot = depot;
        this.calendrier = calendrier;
        this.identifiants = identifiants;
    }

    /** L'autorisation écrite, rubriques a) à e) de 10.26.02, et ses conditions éventuelles (10.26.03). */
    public record DemandeDAutorisationIa(String reference, LocalDate dateDeLEcrit, LocalDate valideDu,
                                         LocalDate valideAu, String natureEtFinalites, String typesDeDonnees,
                                         Set<CategorieDeRenseignements> categories, String mesures, String tiers,
                                         String lieuDeTraitement, String conditions) {

        TermesDeLAutorisationIa termes() {
            return new TermesDeLAutorisationIa(new EcritDeLOrganisme(reference, dateDeLEcrit),
                    new PeriodeDeValidite(valideDu, valideAu), new RubriquesDeLAutorisationIa(natureEtFinalites,
                    typesDeDonnees, categories, mesures, tiers, lieuDeTraitement), conditions);
        }
    }

    /**
     * Restriction ou retrait (10.26.03).
     *
     * @param effectifDu facultatif : aujourd'hui s'il est omis
     * @param texte      conditions imposées, ou motif du retrait
     */
    public record DemandeDeDecisionIa(NatureDeLaDecisionIa nature, String reference, LocalDate dateDeLEcrit,
                                      LocalDate effectifDu, String texte) {
    }

    @Journalise(ActeJournalise.ADMINISTRER_LES_AUTORISATIONS_IA)
    public VueAutorisationIa inscrire(ContexteAutorisation contexte, String code, DemandeDAutorisationIa demande) {
        IdentifiantEtablissement etablissement = exigerExploitation(contexte, code);
        TermesDeLAutorisationIa termes = demande.termes();
        Clock horloge = calendrier.horlogeDe(etablissement);
        AutorisationIa autorisation = new AutorisationIa(identifiants.get(), termes, trace(contexte, horloge), List.of());
        depot.inscrire(etablissement, autorisation);
        return VueAutorisationIa.de(autorisation, LocalDate.now(horloge));
    }

    @Journalise(ActeJournalise.ADMINISTRER_LES_AUTORISATIONS_IA)
    public VueAutorisationIa decider(ContexteAutorisation contexte, String code, UUID autorisation,
                                     DemandeDeDecisionIa demande) {
        IdentifiantEtablissement etablissement = exigerExploitation(contexte, code);
        Clock horloge = calendrier.horlogeDe(etablissement);
        LocalDate aujourdHui = LocalDate.now(horloge);
        DecisionDeLOrganisme decision = new DecisionDeLOrganisme(demande.nature(),
                new EcritDeLOrganisme(demande.reference(), demande.dateDeLEcrit()),
                demande.effectifDu() == null ? aujourdHui : demande.effectifDu(), demande.texte(), trace(contexte, horloge));
        AutorisationIa decidee = depot.de(etablissement).autorisation(autorisation).decider(decision, aujourdHui);
        depot.ajouterDecision(autorisation, decision);
        return VueAutorisationIa.de(decidee, aujourdHui);
    }

    private static TraceDeSaisie trace(ContexteAutorisation contexte, Clock horloge) {
        return new TraceDeSaisie(contexte.identifiantUtilisateur(), horloge.instant());
    }

    private IdentifiantEtablissement exigerExploitation(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(code);
        if (etablissements.parIdentifiant(etablissement).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.plateforme.aucun-etablissement-inscrit-sous-code",
                    "Aucun établissement inscrit sous le code « {{code}} ».",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        return etablissement;
    }
}
