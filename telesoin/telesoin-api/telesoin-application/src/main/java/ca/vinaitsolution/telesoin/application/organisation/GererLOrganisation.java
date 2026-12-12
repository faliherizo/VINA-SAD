package ca.vinaitsolution.telesoin.application.organisation;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Administration des territoires, points de service et équipes (section 8 de l'avis).
 *
 * <p>Décision d'architecture AD-21. La structure organisationnelle <strong>filtre et agrège</strong> ;
 * elle ne cloisonne pas. L'établissement reste la seule barrière (AD-05). Un intervenant de garde
 * qui doit ouvrir le dossier d'un usager d'un autre territoire y parvient — son rôle le lui permet —
 * et l'acte est journalisé. C'est préférable à un refus qu'on contournerait en donnant tous les
 * territoires à tout le monde, ce qui reviendrait à n'avoir aucun découpage du tout.
 *
 * <p>Territoires et unités se <strong>désactivent</strong> sans se supprimer (critère 1.2 du Devis) :
 * ce qui les nomme reste lisible, et rien de neuf ne s'y rattache plus. Le type d'une unité et ses
 * services sont des valeurs de référentiel : une valeur déjà retenue le reste après sa désactivation,
 * seul un choix nouveau doit porter sur une valeur active.
 */
public class GererLOrganisation {

    private final DepotOrganisation depot;
    private final ConsulterLesReferentiels referentiels;

    public GererLOrganisation(DepotOrganisation depot, ConsulterLesReferentiels referentiels) {
        this.depot = depot;
        this.referentiels = referentiels;
    }

    public record CommandeTerritoire(String code, String libelle) {
    }

    public record CommandePointDeService(String code, String codeTerritoire, String libelle,
                                         String adresse) {
    }

    public record CommandeEquipe(String codePointDeService, String libelle, Set<String> membres) {
    }

    /** Nouvelle description d'un territoire; {@code actif} à faux le désactive. */
    public record CommandeModificationTerritoire(String libelle, boolean actif) {
    }

    /** Nouvelle description d'une unité; type et services sont des identifiants de valeurs. */
    public record CommandeModificationPointDeService(String libelle, String adresse, UUID type,
                                                     Set<UUID> services, boolean actif) {
    }

    public record VueTerritoire(String code, String libelle, int pointsDeService, boolean actif) {
    }

    /** Une unité administrative; {@code type} est absent tant qu'on ne l'a pas qualifiée. */
    public record VuePointDeService(String code, String codeTerritoire, String libelle,
                                    String adresse, int equipes, boolean actif, VueChoix type,
                                    List<VueChoix> services) {
    }

    public record VueEquipe(String identifiant, String codePointDeService, String libelle,
                            List<String> membres, boolean active) {
    }

    @Journalise(ActeJournalise.ADMINISTRER_ORGANISATION)
    public String creerUnTerritoire(ContexteAutorisation contexte, CommandeTerritoire commande) {
        contexte.exigerPermission("organisation.organisation.gerer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);

        depot.territoire(contexte, commande.code()).ifPresent(existant -> {
            throw new RegleMetierViolee("refus.application.organisation.territoire-porte-deja-code",
                    "Un territoire porte déjà le code « {{commande}} ».",
                    ParametreDeRefus.texte("commande", String.valueOf(commande.code())));
        });

        Territoire territoire = new Territoire(commande.code(), contexte.etablissement(),
                commande.libelle());
        depot.enregistrerTerritoire(territoire);
        return territoire.code();
    }

    @Journalise(ActeJournalise.ADMINISTRER_ORGANISATION)
    public String creerUnPointDeService(ContexteAutorisation contexte,
                                        CommandePointDeService commande) {
        contexte.exigerPermission("organisation.organisation.gerer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);

        Territoire territoire = depot.territoire(contexte, commande.codeTerritoire())
                .orElseThrow(() -> new RegleMetierViolee("refus.application.organisation.territoire-existe-point-service-orphelin-apparaitrait-aucun",
                        "Le territoire « {{commande}} » n'existe pas : un point de service orphelin n'apparaîtrait dans aucun rapport.",
                        ParametreDeRefus.texte("commande", String.valueOf(commande.codeTerritoire()))));
        if (!territoire.actif()) {
            throw new RegleMetierViolee("refus.application.organisation.territoire-desactive-reactivez-avant-rattacher-nouvelle-unite",
                    "Le territoire « {{territoire}} » est désactivé : réactivez-le avant d'y rattacher une nouvelle unité.",
                    ParametreDeRefus.texte("territoire", String.valueOf(territoire.libelle())));
        }

        depot.pointDeService(contexte, commande.code()).ifPresent(existant -> {
            throw new RegleMetierViolee("refus.application.organisation.point-service-porte-deja-code",
                    "Un point de service porte déjà le code « {{commande}} ».",
                    ParametreDeRefus.texte("commande", String.valueOf(commande.code())));
        });

        PointDeService point = new PointDeService(commande.code(), contexte.etablissement(),
                commande.codeTerritoire(), commande.libelle(), commande.adresse());
        depot.enregistrerPointDeService(point);
        return point.code();
    }

    @Journalise(ActeJournalise.ADMINISTRER_ORGANISATION)
    public String constituerUneEquipe(ContexteAutorisation contexte, CommandeEquipe commande) {
        contexte.exigerPermission("organisation.organisation.gerer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);

        PointDeService unite = depot.pointDeService(contexte, commande.codePointDeService())
                .orElseThrow(() -> new RegleMetierViolee("refus.application.organisation.point-service-existe",
                        "Le point de service « {{commande}} » n'existe pas.",
                        ParametreDeRefus.texte("commande", String.valueOf(commande.codePointDeService()))));
        if (!unite.actif()) {
            throw new RegleMetierViolee("refus.application.organisation.unite-desactivee-equipe-constitue-plus",
                    "L'unité « {{unite}} » est désactivée : une équipe ne s'y constitue plus.",
                    ParametreDeRefus.texte("unite", String.valueOf(unite.libelle())));
        }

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

    /** Renomme, désactive ou réactive un territoire — jamais ne le supprime. */
    @Journalise(ActeJournalise.ADMINISTRER_ORGANISATION)
    public void modifierUnTerritoire(ContexteAutorisation contexte, String code,
                                     CommandeModificationTerritoire commande) {
        contexte.exigerPermission("organisation.organisation.gerer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
        Territoire territoire = depot.territoire(contexte, code)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.organisation.territoire-introuvable",
                        "Territoire introuvable : {{code}}",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
        Territoire renomme = territoire.renomme(commande.libelle());
        depot.enregistrerTerritoire(commande.actif() ? renomme.reactive() : renomme.desactive());
    }

    /**
     * Décrit, désactive ou réactive une unité administrative. Un type ou un service choisi de neuf
     * doit être actif; ceux qu'elle portait déjà le restent, même désactivés depuis.
     */
    @Journalise(ActeJournalise.ADMINISTRER_ORGANISATION)
    public void modifierUnPointDeService(ContexteAutorisation contexte, String code,
                                         CommandeModificationPointDeService commande) {
        contexte.exigerPermission("organisation.organisation.gerer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
        PointDeService unite = depot.pointDeService(contexte, code)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.organisation.unite-introuvable",
                        "Unité introuvable : {{code}}",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
        Optional<IdentifiantValeur> type = Optional.ofNullable(commande.type()).map(IdentifiantValeur::new);
        Set<IdentifiantValeur> services = commande.services() == null ? Set.of()
                : commande.services().stream().map(IdentifiantValeur::new).collect(Collectors.toSet());
        type.filter(choisi -> !unite.type().equals(Optional.of(choisi)))
                .ifPresent(choisi -> exigerActive(contexte, ReferentielsDeLOrganisation.TYPE_D_UNITE, choisi));
        services.stream().filter(service -> !unite.services().contains(service))
                .forEach(service -> exigerActive(contexte, ReferentielsDeLOrganisation.SERVICE_OFFERT, service));
        PointDeService decrite = unite.decrite(commande.libelle(), commande.adresse(), type, services);
        depot.enregistrerPointDeService(commande.actif() ? decrite.reactive() : decrite.desactive());
    }

    public List<VueTerritoire> territoires(ContexteAutorisation contexte) {
        contexte.exigerPermission("organisation.organisation.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_ADMINISTRATION);
        return depot.territoires(contexte).stream()
                .map(territoire -> new VueTerritoire(territoire.code(), territoire.libelle(),
                        depot.pointsDeService(contexte, territoire.code()).size(), territoire.actif()))
                .toList();
    }

    public List<VuePointDeService> pointsDeService(ContexteAutorisation contexte,
                                                   String codeTerritoire) {
        contexte.exigerPermission("organisation.points-de-service.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION,
                Role.ROLE_TS_PARC, Role.ROLE_TS_ADMINISTRATION);
        Function<IdentifiantValeur, ValeurDeReferentiel> types = referentiels.resolveur(
                contexte.etablissement(), ReferentielsDeLOrganisation.TYPE_D_UNITE);
        Function<IdentifiantValeur, ValeurDeReferentiel> services = referentiels.resolveur(
                contexte.etablissement(), ReferentielsDeLOrganisation.SERVICE_OFFERT);
        return depot.pointsDeService(contexte, codeTerritoire).stream()
                .map(point -> new VuePointDeService(point.code(), point.codeTerritoire(),
                        point.libelle(), point.adresse(),
                        depot.equipes(contexte, point.code()).size(), point.actif(),
                        point.type().map(types).map(VueChoix::de).orElse(null),
                        point.services().stream().map(services).map(VueChoix::de)
                                .sorted(Comparator.comparing(VueChoix::libelle)).toList()))
                .toList();
    }

    public List<VueEquipe> equipes(ContexteAutorisation contexte, String codePointDeService) {
        contexte.exigerPermission("organisation.organisation.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_ADMINISTRATION);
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
                Role.ROLE_TS_PARC, Role.ROLE_TS_ADMINISTRATION);
        return depot.equipesDe(contexte, contexte.identifiantUtilisateur()).stream()
                .map(GererLOrganisation::versVue).toList();
    }

    private void exigerActive(ContexteAutorisation contexte, String type, IdentifiantValeur valeur) {
        referentiels.exigerActive(contexte.etablissement(), type, valeur.valeur());
    }

    private Equipe chargerLEquipe(ContexteAutorisation contexte, String identifiant) {
        contexte.exigerPermission("organisation.organisation.gerer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
        IdentifiantEquipe cle;
        try {
            cle = new IdentifiantEquipe(UUID.fromString(identifiant));
        } catch (IllegalArgumentException identifiantMalForme) {
            throw new RessourceIntrouvable("refus.application.organisation.equipe-introuvable",
                    "Équipe introuvable : {{identifiant}}",
                    ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
        }
        Equipe equipe = depot.equipe(contexte, cle)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.organisation.equipe-introuvable",
                        "Équipe introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        contexte.exigerMemeEtablissement(equipe.etablissement());
        return equipe;
    }

    private static VueEquipe versVue(Equipe equipe) {
        return new VueEquipe(equipe.identifiant().valeur().toString(), equipe.codePointDeService(),
                equipe.libelle(), List.copyOf(equipe.membres()), equipe.estActive());
    }
}
