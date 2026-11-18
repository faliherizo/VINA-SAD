package ca.vinaitsolution.telesoin.application.organisation;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Administration des territoires, points de service et équipes (section 8 de l'avis).
 *
 * <p>Décision d'architecture AD-21. La structure organisationnelle <strong>filtre et agrège</strong> ;
 * elle ne cloisonne pas. L'établissement reste la seule barrière (AD-05). Un intervenant de garde
 * qui doit ouvrir le dossier d'un usager d'un autre territoire y parvient — son rôle le lui permet —
 * et l'acte est journalisé. C'est préférable à un refus qu'on contournerait en donnant tous les
 * territoires à tout le monde, ce qui reviendrait à n'avoir aucun découpage du tout.
 */
public class GererLOrganisation {

    private final DepotOrganisation depot;

    public GererLOrganisation(DepotOrganisation depot) {
        this.depot = depot;
    }

    public record CommandeTerritoire(String code, String libelle) {
    }

    public record CommandePointDeService(String code, String codeTerritoire, String libelle,
                                         String adresse) {
    }

    public record CommandeEquipe(String codePointDeService, String libelle, Set<String> membres) {
    }

    public record VueTerritoire(String code, String libelle, int pointsDeService) {
    }

    public record VuePointDeService(String code, String codeTerritoire, String libelle,
                                    String adresse, int equipes) {
    }

    public record VueEquipe(String identifiant, String codePointDeService, String libelle,
                            List<String> membres, boolean active) {
    }

    @Journalise(ActeJournalise.ADMINISTRER_ORGANISATION)
    public String creerUnTerritoire(ContexteAutorisation contexte, CommandeTerritoire commande) {
        contexte.exigerPermission("organisation.organisation.gerer", Role.ROLE_TS_PILOTAGE);

        depot.territoire(contexte, commande.code()).ifPresent(existant -> {
            throw new RegleMetierViolee(
                    "Un territoire porte déjà le code « %s ».".formatted(commande.code()));
        });

        Territoire territoire = new Territoire(commande.code(), contexte.etablissement(),
                commande.libelle());
        depot.enregistrerTerritoire(territoire);
        return territoire.code();
    }

    @Journalise(ActeJournalise.ADMINISTRER_ORGANISATION)
    public String creerUnPointDeService(ContexteAutorisation contexte,
                                        CommandePointDeService commande) {
        contexte.exigerPermission("organisation.organisation.gerer", Role.ROLE_TS_PILOTAGE);

        depot.territoire(contexte, commande.codeTerritoire())
                .orElseThrow(() -> new RegleMetierViolee(
                        "Le territoire « %s » n'existe pas : un point de service orphelin "
                                .formatted(commande.codeTerritoire())
                                + "n'apparaîtrait dans aucun rapport."));

        depot.pointDeService(contexte, commande.code()).ifPresent(existant -> {
            throw new RegleMetierViolee(
                    "Un point de service porte déjà le code « %s ».".formatted(commande.code()));
        });

        PointDeService point = new PointDeService(commande.code(), contexte.etablissement(),
                commande.codeTerritoire(), commande.libelle(), commande.adresse());
        depot.enregistrerPointDeService(point);
        return point.code();
    }

    @Journalise(ActeJournalise.ADMINISTRER_ORGANISATION)
    public String constituerUneEquipe(ContexteAutorisation contexte, CommandeEquipe commande) {
        contexte.exigerPermission("organisation.organisation.gerer", Role.ROLE_TS_PILOTAGE);

        depot.pointDeService(contexte, commande.codePointDeService())
                .orElseThrow(() -> new RegleMetierViolee(
                        "Le point de service « %s » n'existe pas."
                                .formatted(commande.codePointDeService())));

        Equipe equipe = Equipe.constituer(new IdentifiantEquipe(UUID.randomUUID()),
                contexte.etablissement(), commande.codePointDeService(), commande.libelle(),
                commande.membres());
        depot.enregistrerEquipe(equipe);
        return equipe.identifiant().valeur().toString();
    }

    @Journalise(ActeJournalise.ADMINISTRER_ORGANISATION)
    public void ajouterUnMembre(ContexteAutorisation contexte, String identifiantEquipe,
                                String membre) {
        Equipe equipe = chargerLEquipe(contexte, identifiantEquipe);
        equipe.ajouterUnMembre(membre);
        depot.enregistrerEquipe(equipe);
    }

    @Journalise(ActeJournalise.ADMINISTRER_ORGANISATION)
    public void retirerUnMembre(ContexteAutorisation contexte, String identifiantEquipe,
                                String membre) {
        Equipe equipe = chargerLEquipe(contexte, identifiantEquipe);
        equipe.retirerUnMembre(membre);
        depot.enregistrerEquipe(equipe);
    }

    @Journalise(ActeJournalise.ADMINISTRER_ORGANISATION)
    public void desactiverUneEquipe(ContexteAutorisation contexte, String identifiantEquipe) {
        Equipe equipe = chargerLEquipe(contexte, identifiantEquipe);
        equipe.desactiver();
        depot.enregistrerEquipe(equipe);
    }

    public List<VueTerritoire> territoires(ContexteAutorisation contexte) {
        contexte.exigerPermission("organisation.organisation.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION);
        return depot.territoires(contexte).stream()
                .map(territoire -> new VueTerritoire(territoire.code(), territoire.libelle(),
                        depot.pointsDeService(contexte, territoire.code()).size()))
                .toList();
    }

    public List<VuePointDeService> pointsDeService(ContexteAutorisation contexte,
                                                   String codeTerritoire) {
        contexte.exigerPermission("organisation.points-de-service.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION,
                Role.ROLE_TS_PARC);
        return depot.pointsDeService(contexte, codeTerritoire).stream()
                .map(point -> new VuePointDeService(point.code(), point.codeTerritoire(),
                        point.libelle(), point.adresse(),
                        depot.equipes(contexte, point.code()).size()))
                .toList();
    }

    public List<VueEquipe> equipes(ContexteAutorisation contexte, String codePointDeService) {
        contexte.exigerPermission("organisation.organisation.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION);
        return depot.equipes(contexte, codePointDeService).stream().map(GererLOrganisation::versVue)
                .toList();
    }

    /**
     * Équipes de l'utilisateur courant — sert le filtrage par défaut de ses listes.
     *
     * <p>Exige la permission de qui travaille dans un point de service : ce sont exactement les
     * rôles que la porte du transport admettait (le parc compris), qui ne filtre donc plus par rôle
     * codé (DYN-09). Sans vérification ici, l'adresse ne pouvait pas quitter cette porte.
     */
    public List<VueEquipe> mesEquipes(ContexteAutorisation contexte) {
        contexte.exigerPermission("organisation.points-de-service.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION,
                Role.ROLE_TS_PARC);
        return depot.equipesDe(contexte, contexte.identifiantUtilisateur()).stream()
                .map(GererLOrganisation::versVue).toList();
    }

    private Equipe chargerLEquipe(ContexteAutorisation contexte, String identifiant) {
        contexte.exigerPermission("organisation.organisation.gerer", Role.ROLE_TS_PILOTAGE);
        IdentifiantEquipe cle;
        try {
            cle = new IdentifiantEquipe(UUID.fromString(identifiant));
        } catch (IllegalArgumentException identifiantMalForme) {
            throw new RessourceIntrouvable("Équipe introuvable : " + identifiant);
        }
        Equipe equipe = depot.equipe(contexte, cle)
                .orElseThrow(() -> new RessourceIntrouvable("Équipe introuvable : " + identifiant));
        contexte.exigerMemeEtablissement(equipe.etablissement());
        return equipe;
    }

    private static VueEquipe versVue(Equipe equipe) {
        return new VueEquipe(equipe.identifiant().valeur().toString(), equipe.codePointDeService(),
                equipe.libelle(), List.copyOf(equipe.membres()), equipe.estActive());
    }
}
