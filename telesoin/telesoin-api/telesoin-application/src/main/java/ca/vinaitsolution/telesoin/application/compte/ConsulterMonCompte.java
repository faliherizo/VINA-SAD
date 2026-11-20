package ca.vinaitsolution.telesoin.application.compte;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Ce que la plateforme sait de la personne connectée.
 *
 * <p>L'écran « Mon compte » répond à trois questions que personne ne pouvait poser jusqu'ici :
 * <em>qui suis-je pour cette application</em>, <em>qu'ai-je le droit d'y faire</em>, et — pour un
 * usager — <em>qui a accès à mon dossier</em>.
 *
 * <p>La troisième est la plus importante, et elle relève du droit : la section 10.5 de l'avis exige
 * que le consentement soit révocable. Un consentement qu'on ne peut pas <strong>voir</strong> ne
 * peut pas être révoqué en pratique — l'usager ignore ce qu'il a accordé, et à qui.
 *
 * <p>Les rôles sont rendus avec leur <strong>portée en langage ordinaire</strong>. « ROLE_TS_PARC »
 * ne dit rien à la personne qui le porte ; « vous gérez l'inventaire des appareils » se vérifie
 * d'un coup d'œil, et une habilitation excessive se repère avant d'être exploitée.
 */
public class ConsulterMonCompte {

    private final DepotConsentements depotConsentements;
    private final DepotOrganisation depotOrganisation;
    private final ConsulterLesReferentiels referentiels;
    private final Clock horloge;

    public ConsulterMonCompte(DepotConsentements depotConsentements, DepotOrganisation depotOrganisation,
                              ConsulterLesReferentiels referentiels, Clock horloge) {
        this.depotConsentements = depotConsentements;
        this.depotOrganisation = depotOrganisation;
        this.referentiels = referentiels;
        this.horloge = horloge;
    }

    public record VueRole(String code, String libelle, String portee) {
    }

    public record VueEquipe(String identifiant, String libelle, String pointDeService) {
    }

    /**
     * Un accès accordé par l'usager à un tiers, tel qu'il doit pouvoir le relire et le retirer;
     * {@code typeBeneficiaire} est l'identifiant de la valeur du référentiel « type-de-beneficiaire ».
     */
    public record AccesAccorde(String identifiant, String beneficiaire, String typeBeneficiaire,
                               String libelleType, boolean consultation, boolean saisie,
                               boolean notifications, Instant accordeA, Instant revoqueA,
                               boolean actif) {
    }

    public record MonCompte(String identifiant, String etablissement, List<VueRole> roles,
                            List<VueEquipe> equipes, List<AccesAccorde> accesAccordes,
                            boolean estUnUsager, boolean estUnProfessionnel) {
    }

    public MonCompte executer(ContexteAutorisation contexte) {
        Instant maintenant = horloge.instant();

        List<VueRole> roles = contexte.roles().stream()
                .sorted(Comparator.comparing(Enum::name))
                .map(ConsulterMonCompte::versVue)
                .toList();

        boolean estUnUsager = contexte.possede(Role.ROLE_TS_USAGER);
        boolean estUnProfessionnel = contexte.possedeUnDes(Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC,
                Role.ROLE_TS_EXTRACTION);

        // Les équipes ne concernent que les professionnels : les demander pour un usager
        // produirait une liste toujours vide, et une section vide se lit comme une anomalie.
        List<VueEquipe> equipes = estUnProfessionnel
                ? depotOrganisation.equipesDe(contexte, contexte.identifiantUtilisateur()).stream()
                        .map(ConsulterMonCompte::versVue).toList()
                : List.of();

        List<AccesAccorde> acces = estUnUsager
                ? accesAccordesPar(contexte, maintenant)
                : List.of();

        return new MonCompte(contexte.identifiantUtilisateur(), contexte.etablissement().code(),
                roles, equipes, acces, estUnUsager, estUnProfessionnel);
    }

    /**
     * Accès que l'usager a accordés sur son propre dossier.
     *
     * <p>Les consentements révoqués figurent dans la liste, marqués comme tels. Les masquer
     * donnerait à croire qu'ils n'ont jamais existé, alors que la trace de ce qui a été accordé puis
     * retiré fait partie du dossier — et c'est ce que l'usager veut vérifier quand il doute.
     */
    private List<AccesAccorde> accesAccordesPar(ContexteAutorisation contexte, Instant maintenant) {
        IdentifiantUsager usager;
        try {
            usager = IdentifiantUsager.de(contexte.identifiantUtilisateur());
        } catch (RuntimeException identifiantNonConforme) {
            // Un compte porteur du rôle d'usager mais dont l'identifiant n'est pas celui d'un
            // usager suivi : la liste est vide plutôt que la requête en erreur.
            return List.of();
        }

        // Un type désactivé depuis l'octroi se relit avec son libellé : l'usager doit reconnaître
        // ce qu'il a accordé, même sous une catégorie que l'établissement n'offre plus.
        Function<IdentifiantValeur, ValeurDeReferentiel> types = referentiels.resolveur(contexte.etablissement(),
                Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE);
        return depotConsentements.deLUsager(contexte, usager).stream()
                .map(consentement -> versVue(consentement, types.apply(consentement.typeBeneficiaire()), maintenant))
                .sorted(Comparator.comparing(AccesAccorde::beneficiaire))
                .toList();
    }

    private static AccesAccorde versVue(Consentement consentement, ValeurDeReferentiel type, Instant maintenant) {
        return new AccesAccorde(
                consentement.identifiant().toString(),
                consentement.beneficiaire(),
                type.id().valeur().toString(),
                type.libelles().francais(),
                consentement.autoriseLaConsultationA(maintenant),
                consentement.autoriseLaSaisieA(maintenant),
                consentement.autoriseLesNotificationsA(maintenant),
                consentement.accordeA(),
                consentement.revoqueA().orElse(null),
                consentement.estActifA(maintenant));
    }

    private static VueEquipe versVue(Equipe equipe) {
        return new VueEquipe(equipe.identifiant().valeur().toString(), equipe.libelle(),
                equipe.codePointDeService());
    }

    /**
     * Portée d'un rôle, en langage ordinaire.
     *
     * <p>Un code d'habilitation ne dit rien à la personne qui le porte. Décrire ce qu'il permet est
     * ce qui rend une habilitation excessive repérable par son titulaire lui-même — souvent la
     * seule personne à savoir qu'elle est excessive.
     */
    private static VueRole versVue(Role role) {
        return switch (role) {
            case ROLE_TS_INTERVENANT -> new VueRole(role.name(), "Intervenant clinique",
                    "Vous consultez les dossiers de votre établissement, traitez les alertes, "
                            + "documentez vos interventions et échangez avec les usagers.");
            case ROLE_TS_INSCRIPTION -> new VueRole(role.name(), "Inscription au suivi",
                    "Vous inscrivez un usager, suspendez, réactivez ou clôturez son suivi, et "
                            + "recueillez les consentements de ses proches.");
            case ROLE_TS_PILOTAGE -> new VueRole(role.name(), "Pilotage clinique",
                    "Vous rédigez les protocoles et les questionnaires, publiez le contenu "
                            + "éducatif et produisez les rapports.");
            case ROLE_TS_PARC -> new VueRole(role.name(), "Gestion du parc",
                    "Vous gérez l'inventaire des appareils, leur attribution, leur récupération "
                            + "et leur désinfection.");
            case ROLE_TS_EXTRACTION -> new VueRole(role.name(), "Extraction des données",
                    "Vous extrayez les jeux de données d'évaluation. Ils sont pseudonymisés : "
                            + "aucun nom d'usager n'en sort.");
            case ROLE_TS_MILIEU_VIE -> new VueRole(role.name(), "Personnel de milieu de vie",
                    "Vous accompagnez les résidents qui vous y ont autorisé, dans la limite de "
                            + "ce que chacun a consenti.");
            case ROLE_TS_PARTENAIRE -> new VueRole(role.name(), "Partenaire du réseau",
                    "Vous répondez aux demandes que l'établissement oriente vers votre organisation et "
                            + "suivez les mandats qu'il vous confie, dans la limite de ce que chaque usager a "
                            + "consenti.");
            case ROLE_TS_PROCHE -> new VueRole(role.name(), "Proche aidant",
                    "Vous accompagnez les personnes qui vous y ont autorisé, dans la limite de "
                            + "ce que chacune a consenti.");
            case ROLE_TS_USAGER -> new VueRole(role.name(), "Usager suivi",
                    "Vous transmettez vos mesures, répondez aux questionnaires et échangez avec "
                            + "votre équipe. Vous décidez qui d'autre peut voir votre suivi.");
            case ROLE_TS_ADMINISTRATION -> new VueRole(role.name(), "Administration des comptes",
                    "Vous ouvrez et fermez les accès de votre établissement. Ce rôle ne donne "
                            + "accès à aucune donnée de santé.");
            case ROLE_TS_SUPER_ADMIN -> new VueRole(role.name(), "Exploitant de la plateforme",
                    "Vous inscrivez les établissements au registre et leur ouvrez leur premier "
                            + "compte d'administration. Ce rôle ne donne accès à aucune donnée de "
                            + "santé, dans aucun établissement.");
        };
    }
}
