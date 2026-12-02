package ca.vinaitsolution.telesoin.application.travaux;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.travaux.AnnonceDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.DepotFenetresDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.EnvironnementDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.FenetreDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.NatureDeLAvis;
import ca.vinaitsolution.telesoin.domain.travaux.PlageDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.PolitiqueDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.PorteeDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.RegistreDesAvisDeTravaux;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Devis 14.8, 17.1 et 13.8 (ADR-0187) — l'exploitation inscrit une fenêtre de travaux par environnement; la plateforme
 * la refuse si l'avis vient trop tard ou si elle porte le mois au-delà du plafond, puis avise les contacts des
 * établissements touchés. Une fenêtre s'annule avant son début, et l'annulation est elle aussi annoncée.
 *
 * <p>Réservé à l'exploitation de la plateforme : des travaux touchent la plateforme, au-dessus des établissements.
 */
public class PlanifierLesTravaux {

    private final DepotFenetresDeTravaux depot;
    private final DepotEtablissements etablissements;
    private final PolitiqueDesTravaux politique;
    private final AviserLesEtablissements avis;
    private final RegistreDesAvisDeTravaux registre;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    public PlanifierLesTravaux(Regles regles, AviserLesEtablissements avis, Clock horloge,
                               Supplier<UUID> identifiants) {
        this.depot = regles.depot();
        this.etablissements = regles.etablissements();
        this.politique = regles.politique();
        this.registre = regles.registre();
        this.avis = avis;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /** Les fenêtres déjà inscrites, le registre des établissements, la politique et le registre des avis. */
    public record Regles(DepotFenetresDeTravaux depot, DepotEtablissements etablissements,
                         PolitiqueDesTravaux politique, RegistreDesAvisDeTravaux registre) {
    }

    /**
     * Une fenêtre telle que saisie : le domaine en décide la validité.
     *
     * @param etablissements ignorés si les travaux touchent toute la plateforme
     */
    public record Saisie(EnvironnementDesTravaux environnement, Instant debut, Instant fin, boolean touteLaPlateforme,
                         Set<String> etablissements, String motif, String motifEnAnglais, boolean urgente,
                         boolean exclueDuCalcul) {
    }

    /** Les règles en vigueur, pour que l'écran les dise sans les redéclarer. */
    public record VueDesRegles(int preavisEssaiEtFormation, int preavisProduction, long preavisDExclusionEnJours,
                               long plafondMensuelEnMinutes, long dureeMaximaleEnMinutes) {

        static VueDesRegles enVigueur() {
            return new VueDesRegles(EnvironnementDesTravaux.ESSAI_ET_FORMATION.joursOuvrablesDePreavis(),
                    EnvironnementDesTravaux.PRODUCTION.joursOuvrablesDePreavis(),
                    PolitiqueDesTravaux.PREAVIS_D_EXCLUSION.toDays(), PolitiqueDesTravaux.PLAFOND_MENSUEL.toMinutes(),
                    PlageDeTravaux.DUREE_MAXIMALE.toMinutes());
        }
    }

    public record VueDesTravaux(List<VueFenetreDeTravaux> fenetres, VueDesRegles regles) {

        public VueDesTravaux {
            fenetres = List.copyOf(fenetres);
        }
    }

    public VueDesTravaux lister(ContexteAutorisation contexte) {
        exigerExploitation(contexte);
        return new VueDesTravaux(depot.toutes().stream().map(this::versVue).toList(), VueDesRegles.enVigueur());
    }

    @Journalise(ActeJournalise.PLANIFIER_DES_TRAVAUX)
    public VueFenetreDeTravaux planifier(ContexteAutorisation contexte, Saisie saisie) {
        exigerExploitation(contexte);
        AnnonceDeTravaux annonce = new AnnonceDeTravaux(saisie.environnement(),
                new PlageDeTravaux(saisie.debut(), saisie.fin()), portee(saisie),
                new AnnonceDeTravaux.Motif(saisie.motif(), saisie.motifEnAnglais()),
                new AnnonceDeTravaux.Regime(saisie.urgente(), saisie.exclueDuCalcul()));
        Instant maintenant = horloge.instant();
        politique.exigerAdmissible(annonce, maintenant, depot.toutes());
        FenetreDeTravaux fenetre = FenetreDeTravaux.annoncer(identifiants.get(), annonce,
                new FenetreDeTravaux.Signature(contexte.identifiantUtilisateur(), maintenant));
        depot.enregistrer(fenetre);
        avis.aviser(fenetre, NatureDeLAvis.ANNONCE);
        return versVue(fenetre);
    }

    @Journalise(ActeJournalise.ANNULER_DES_TRAVAUX)
    public VueFenetreDeTravaux annuler(ContexteAutorisation contexte, UUID identifiant) {
        exigerExploitation(contexte);
        FenetreDeTravaux annulee = depot.parIdentifiant(identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.travaux.fenetre-introuvable",
                        "Aucune fenêtre de travaux sous l'identifiant « {{identifiant}} ».",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))))
                .annuler(new FenetreDeTravaux.Signature(contexte.identifiantUtilisateur(), horloge.instant()));
        depot.enregistrer(annulee);
        avis.aviser(annulee, NatureDeLAvis.ANNULATION);
        return versVue(annulee);
    }

    private PorteeDesTravaux portee(Saisie saisie) {
        if (saisie.touteLaPlateforme()) {
            return PorteeDesTravaux.deTouteLaPlateforme();
        }
        Set<String> codes = saisie.etablissements() == null ? Set.of() : saisie.etablissements();
        return PorteeDesTravaux.des(codes.stream().map(this::inscrit).collect(Collectors.toSet()));
    }

    private IdentifiantEtablissement inscrit(String code) {
        IdentifiantEtablissement identifiant = new IdentifiantEtablissement(code);
        if (etablissements.parIdentifiant(identifiant).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.travaux.etablissement-introuvable",
                    "Aucun établissement inscrit sous le code « {{code}} ».", ParametreDeRefus.texte("code", code));
        }
        return identifiant;
    }

    private VueFenetreDeTravaux versVue(FenetreDeTravaux fenetre) {
        return VueFenetreDeTravaux.de(fenetre, registre.de(fenetre.identifiant()));
    }

    private static void exigerExploitation(ContexteAutorisation contexte) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
    }
}
