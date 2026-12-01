package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotMilieuxDeVie;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.HistoriqueDesMilieuxDeVie;
import ca.vinaitsolution.telesoin.domain.usager.HistoriqueDesMilieuxDeVie.Periode;
import ca.vinaitsolution.telesoin.domain.usager.MilieuDeVie;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.RessourcesDesMilieuxDeVie;
import ca.vinaitsolution.telesoin.domain.usager.RessourcesDesMilieuxDeVie.RessourceDuMilieuDeVie;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Le milieu de vie au dossier de l'usager (addenda 1, Q15; critères 3.2 et 8.3; ADR-0172) : le lire, avec son
 * historique, et en déclarer un nouveau depuis un jour — sous les droits de la fiche usager (ADR-0026).
 *
 * <p>Un milieu se déclare, il ne se réécrit pas : un déménagement ou une admission en ressource vaut depuis son jour,
 * une correction du même jour remplace la déclaration précédente sans l'effacer. Une ressource nommée doit être au
 * répertoire des partenaires de l'établissement; sans adresse saisie, le milieu prend celle de la ressource.
 */
public class GererLeMilieuDeVie {

    static final String CONSULTER = "usager.fiches.consulter";
    static final String MODIFIER = "usager.fiches.modifier";

    private final DepotUsagers usagers;
    private final DepotMilieuxDeVie milieux;
    private final RessourcesDesMilieuxDeVie ressources;
    private final ConsulterLesReferentiels referentiels;
    private final CalendrierDesEtablissements calendrier;
    private final Supplier<UUID> identifiants;

    /** Les sources du milieu de vie; le calendrier et les identifiants sont injectés pour des essais déterministes. */
    public record Sources(DepotUsagers usagers, DepotMilieuxDeVie milieux, RessourcesDesMilieuxDeVie ressources,
                          ConsulterLesReferentiels referentiels) {
    }

    public GererLeMilieuDeVie(Sources sources, CalendrierDesEtablissements calendrier, Supplier<UUID> identifiants) {
        this.usagers = sources.usagers();
        this.milieux = sources.milieux();
        this.ressources = sources.ressources();
        this.referentiels = sources.referentiels();
        this.calendrier = calendrier;
        this.identifiants = identifiants;
    }

    /**
     * Le milieu déclaré, depuis un jour.
     *
     * @param ressource la ressource du répertoire des partenaires qui héberge l'usager, facultative
     * @param adresse   facultative si la ressource a une adresse au répertoire : le milieu la prend
     */
    public record CommandeMilieu(UUID type, UUID ressource, String precision, String adresse, LocalDate depuis) {
    }

    public record VueRessource(String identifiant, String nom, String adresse) {

        static VueRessource de(RessourceDuMilieuDeVie ressource) {
            return new VueRessource(ressource.identifiant().toString(), ressource.nom(),
                    ressource.adresse().orElse(null));
        }
    }

    /**
     * Une période de l'historique.
     *
     * @param milieu    le milieu en clair : type, ressource et précision
     * @param jusquAu   le dernier jour où il vaut, si un autre milieu le suit
     * @param remplacee vrai si une déclaration du même jour, plus récente, l'a corrigée
     */
    public record VuePeriode(String identifiant, VueChoix type, VueRessource ressource, String precision,
                             String adresse, String milieu, LocalDate depuis, LocalDate jusquAu, boolean enVigueur,
                             boolean remplacee, String declarePar, Instant declareLe) {
    }

    /**
     * Le milieu de vie de l'usager aujourd'hui, et l'historique, le plus récent d'abord.
     *
     * @param ressources les ressources qu'on peut nommer; vide pour qui ne peut pas modifier la fiche
     */
    public record VueMilieuxDeVie(String usager, VuePeriode enVigueur, List<VuePeriode> periodes,
                                  List<VueRessource> ressources) {
    }

    @Journalise(ActeJournalise.CONSULTER_LE_MILIEU_DE_VIE)
    public VueMilieuxDeVie consulter(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION,
                Role.ROLE_TS_PILOTAGE);
        exigerLUsager(contexte, usager);
        return vue(contexte, usager);
    }

    @Journalise(ActeJournalise.DECLARER_UN_MILIEU_DE_VIE)
    public VueMilieuxDeVie declarer(ContexteAutorisation contexte, IdentifiantUsager usager, CommandeMilieu commande) {
        contexte.exigerPermission(MODIFIER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION);
        exigerLUsager(contexte, usager);
        if (commande == null) {
            throw new RegleMetierViolee("refus.application.usager.declarez-le-milieu-de-vie",
                    "Déclarez le milieu de vie : son type, son adresse et le jour depuis lequel l'usager y vit.");
        }
        Optional<RessourceDuMilieuDeVie> ressource = ressourceNommee(contexte, commande.ressource());
        String adresse = commande.adresse() == null || commande.adresse().isBlank()
                ? ressource.flatMap(RessourceDuMilieuDeVie::adresse).orElse(commande.adresse()) : commande.adresse();
        MilieuDeVie.Lieu lieu = new MilieuDeVie.Lieu(type(contexte, commande.type()),
                ressource.map(RessourceDuMilieuDeVie::identifiant), Optional.ofNullable(commande.precision()), adresse);
        milieux.declarer(new MilieuDeVie(identifiants.get(), usager, contexte.etablissement(), lieu, commande.depuis(),
                new MilieuDeVie.Declaration(contexte.identifiantUtilisateur(),
                        calendrier.horlogeDe(contexte.etablissement()).instant())));
        return vue(contexte, usager);
    }

    private VueMilieuxDeVie vue(ContexteAutorisation contexte, IdentifiantUsager usager) {
        LocalDate aujourdHui = calendrier.aujourdHui(contexte.etablissement());
        MilieuxEnClair enClair = MilieuxEnClair.pour(contexte, referentiels, ressources);
        List<VuePeriode> periodes = new ArrayList<>();
        VuePeriode enVigueur = null;
        for (Periode periode : HistoriqueDesMilieuxDeVie.de(milieux.deLUsager(contexte, usager)).periodes()) {
            VuePeriode vue = vue(periode, enClair, aujourdHui);
            periodes.add(vue);
            enVigueur = vue.enVigueur() ? vue : enVigueur;
        }
        return new VueMilieuxDeVie(usager.toString(), enVigueur, List.copyOf(periodes), proposees(contexte));
    }

    private static VuePeriode vue(Periode periode, MilieuxEnClair enClair, LocalDate aujourdHui) {
        MilieuDeVie milieu = periode.milieu();
        MilieuxEnClair.Description description = enClair.decrire(milieu);
        Optional<RessourceDuMilieuDeVie> ressource = description.ressource();
        return new VuePeriode(milieu.identifiant().toString(), description.type(),
                ressource.isPresent() ? VueRessource.de(ressource.get()) : null, milieu.lieu().precision().orElse(null),
                milieu.lieu().adresse(), description.milieu(), milieu.depuis(), periode.jusquAu().orElse(null),
                periode.vautLe(aujourdHui), periode.remplacee(), milieu.declaration().par(), milieu.declaration().le());
    }

    private List<VueRessource> proposees(ContexteAutorisation contexte) {
        if (!contexte.possedePermission(MODIFIER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION)) {
            return List.of();
        }
        List<VueRessource> vues = new ArrayList<>();
        for (RessourceDuMilieuDeVie ressource : ressources.proposees(contexte)) {
            vues.add(VueRessource.de(ressource));
        }
        return List.copyOf(vues);
    }

    private Optional<RessourceDuMilieuDeVie> ressourceNommee(ContexteAutorisation contexte, UUID ressource) {
        if (ressource == null) {
            return Optional.empty();
        }
        Optional<RessourceDuMilieuDeVie> trouvee = ressources.ressource(contexte, ressource);
        if (trouvee.isEmpty()) {
            throw new RegleMetierViolee("refus.application.usager.ressource-milieu-de-vie-hors-repertoire",
                    "Cette ressource n'est pas au répertoire des partenaires de l'établissement.");
        }
        return trouvee;
    }

    private IdentifiantValeur type(ContexteAutorisation contexte, UUID type) {
        if (type == null) {
            return null;
        }
        return referentiels.exigerActive(contexte.etablissement(), ReferentielsDeLaFiche.MILIEU_DE_VIE, type).id();
    }

    private void exigerLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        if (usagers.parIdentifiant(contexte, usager).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.usager.aucune-fiche-usager",
                    "Aucune fiche pour cet usager.");
        }
    }
}
