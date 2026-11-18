package ca.vinaitsolution.telesoin.application.communication;

import ca.vinaitsolution.telesoin.domain.communication.RegistreDePresence;
import ca.vinaitsolution.telesoin.domain.communication.RoleCorrespondant;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Qui l'on peut appeler à propos d'un usager, et qui est joignable maintenant.
 *
 * <p>Sans cette liste, l'appel se lançait « vers le dossier » sans que l'appelant sache si quelqu'un
 * était là pour décrocher. Pour un usager, c'est décisif : composer un numéro qui sonne dans le vide
 * décourage d'essayer une seconde fois, et le télésuivi perd le seul canal par lequel il aurait
 * signalé qu'il ne va pas bien.
 *
 * <p>Trois décisions gouvernent ce qui est montré :
 *
 * <ul>
 *   <li><strong>la liste ne révèle rien de plus que le dossier.</strong> Elle est régie par la même
 *       règle d'accès que le reste : équipe de l'épisode, tiers consentis, usager lui-même. Un
 *       proche sans consentement ne voit pas qui s'occupe de l'usager ;</li>
 *   <li><strong>chacun est nommé avec sa qualité.</strong> Une liste d'identifiants sans titre
 *       conduit à appeler la mauvaise personne ;</li>
 *   <li><strong>« hors ligne » n'empêche pas d'appeler.</strong> L'appel sonne, et l'absence de
 *       réponse est consignée comme un appel manqué — signal utile. Griser la personne priverait
 *       l'équipe de la possibilité de faire sonner un usager dont l'écran est en veille.</li>
 * </ul>
 *
 * <p>Les noms affichés sont pour l'instant les identifiants de connexion : la plateforme n'a pas
 * d'annuaire, et en improviser un ferait diverger deux sources de vérité sur l'identité des
 * personnes. Ils viendront du fournisseur d'identité de l'Établissement, au même moment que
 * l'authentification.
 */
public class ConsulterLesCorrespondants {

    private final DepotEpisodesSuivi depotEpisodes;
    private final DepotOrganisation depotOrganisation;
    private final DepotConsentements depotConsentements;
    private final RegistreDePresence presences;
    private final DepotProfils depotProfils;
    private final ConsulterLesReferentiels referentiels;
    private final Clock horloge;

    /** Les dépendances, regroupées : le référentiel des métiers s'ajoute aux dépôts (FONC-T03). */
    public record Sources(DepotEpisodesSuivi depotEpisodes, DepotOrganisation depotOrganisation,
                          DepotConsentements depotConsentements, RegistreDePresence presences,
                          DepotProfils depotProfils, ConsulterLesReferentiels referentiels) {
    }

    public ConsulterLesCorrespondants(Sources sources, Clock horloge) {
        this.depotEpisodes = sources.depotEpisodes();
        this.depotOrganisation = sources.depotOrganisation();
        this.depotConsentements = sources.depotConsentements();
        this.presences = sources.presences();
        this.depotProfils = sources.depotProfils();
        this.referentiels = sources.referentiels();
        this.horloge = horloge;
    }

    public record Correspondant(String identifiant, String nomAffichage, String role,
                                String libelleRole, String profession, String libelleProfession,
                                boolean avecPhoto, boolean enLigne) {
    }

    public List<Correspondant> executer(ContexteAutorisation contexte, IdentifiantUsager usager) {
        Instant maintenant = horloge.instant();
        AccesAuDossier.exiger(contexte, usager, AccesAuDossier.Action.CONSULTER,
                depotConsentements.dontBeneficie(contexte.identifiantUtilisateur()), maintenant);

        Set<String> enLigne = presences.enLigne();
        List<Correspondant> correspondants = new ArrayList<>();

        // L'usager lui-même : c'est lui que l'équipe appelle, et il ne figure évidemment pas dans
        // sa propre liste.
        if (!contexte.identifiantUtilisateur().equals(usager.toString())) {
            correspondants.add(versCorrespondant(usager.toString(), RoleCorrespondant.USAGER,
                    enLigne));
        }

        correspondants.addAll(equipeDeSoins(contexte, usager, enLigne));
        correspondants.addAll(tiersConsentis(contexte, usager, maintenant, enLigne));

        List<Correspondant> retenus = correspondants.stream()
                .filter(correspondant -> !correspondant.identifiant()
                        .equals(contexte.identifiantUtilisateur()))
                .toList();

        // Les profils sont demandés en une fois : un dossier suivi par une équipe de dix personnes
        // ferait sinon onze allers-retours pour afficher dix noms.
        Map<String, ProfilUtilisateur> profils = depotProfils
                .parIdentifiants(retenus.stream().map(Correspondant::identifiant).toList(),
                        contexte.etablissement())
                .stream()
                .collect(Collectors.toMap(ProfilUtilisateur::identifiantUtilisateur,
                        profil -> profil, (premier, second) -> premier));

        Referentiel professions = referentiels.referentiel(contexte.etablissement(),
                ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION);
        return retenus.stream()
                .map(correspondant -> enrichir(correspondant, profils.get(correspondant.identifiant()),
                        professions))
                .sorted(Comparator.comparing(Correspondant::role)
                        .thenComparing(Correspondant::nomAffichage))
                .toList();
    }

    /**
     * Ajoute ce que la personne a déclaré d'elle-même.
     *
     * <p>Sans profil renseigné, l'identifiant de connexion reste affiché : c'est laid, et c'est
     * honnête. Inventer un nom à partir de l'identifiant produirait des « Inf Tremblay » là où la
     * personne s'appelle autrement, et un usager qui appelle se fie à ce nom. Le métier est alors
     * la valeur générique de l'établissement (« Autre »), comme pour un profil vierge.
     */
    private static Correspondant enrichir(Correspondant correspondant, ProfilUtilisateur profil,
                                          Referentiel professions) {
        if (profil == null) {
            Optional<ValeurDeReferentiel> generique = ProfilUtilisateur.professionGenerique(professions);
            return new Correspondant(correspondant.identifiant(), correspondant.nomAffichage(),
                    correspondant.role(), correspondant.libelleRole(),
                    generique.map(valeur -> valeur.id().valeur().toString()).orElse(null),
                    generique.map(valeur -> valeur.libelles().francais()).orElse(null),
                    false, correspondant.enLigne());
        }
        return new Correspondant(correspondant.identifiant(), profil.nomAffichage(),
                correspondant.role(), correspondant.libelleRole(),
                profil.professionMontree(professions).map(valeur -> valeur.id().valeur().toString()).orElse(null),
                profil.libelleProfession(professions).orElse(null), profil.photo().isPresent(),
                correspondant.enLigne());
    }

    /**
     * Membres de l'équipe responsable de l'épisode.
     *
     * <p>L'équipe, non « tous les intervenants de l'établissement » : présenter à un usager la
     * liste complète du personnel reviendrait à lui demander de choisir qui l'a soigné, et à
     * exposer un organigramme qui ne le concerne pas.
     */
    private List<Correspondant> equipeDeSoins(ContexteAutorisation contexte, IdentifiantUsager usager,
                                              Set<String> enLigne) {
        Optional<EpisodeSuivi> episode = depotEpisodes.episodeOuvertDe(contexte, usager);
        if (episode.isEmpty() || episode.get().equipeResponsable().isEmpty()) {
            return List.of();
        }

        return depotOrganisation.equipe(contexte, episode.get().equipeResponsable().orElseThrow())
                .map(Equipe::membres)
                .orElseGet(Set::of)
                .stream()
                .map(membre -> versCorrespondant(membre, RoleCorrespondant.EQUIPE_DE_SOINS, enLigne))
                .toList();
    }

    /**
     * Proches aidants et personnel de milieu de vie, dans la limite de ce qui a été consenti.
     *
     * <p>Un consentement révoqué disparaît de la liste au même instant : elle est reconstruite à
     * chaque appel, jamais conservée. C'est la même exigence que pour l'accès au dossier, et pour la
     * même raison — un accès retiré doit produire un effet immédiat.
     *
     * <p>Le titre se lit sur l'attribut du type de bénéficiaire (FONC-T03), à chaque appel lui aussi :
     * un type que l'établissement crée ou reclasse est titré comme il l'a déclaré.
     */
    private List<Correspondant> tiersConsentis(ContexteAutorisation contexte, IdentifiantUsager usager,
                                               Instant maintenant, Set<String> enLigne) {
        if (!contexte.possedeUnDes(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_USAGER)) {
            // Un proche ne se voit pas offrir d'appeler les autres proches : le lien qui l'autorise
            // le lie à l'usager, non au reste de son entourage.
            return List.of();
        }

        Set<String> deja = new LinkedHashSet<>();
        Function<IdentifiantValeur, ValeurDeReferentiel> types = referentiels.resolveur(contexte.etablissement(),
                Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE);
        return depotConsentements.deLUsager(contexte, usager).stream()
                .filter(consentement -> consentement.estActifA(maintenant))
                .filter(consentement -> deja.add(consentement.beneficiaire()))
                .map(consentement -> versCorrespondant(consentement.beneficiaire(),
                        RoleCorrespondant.duTypeDeBeneficiaire(types.apply(consentement.typeBeneficiaire())),
                        enLigne))
                .toList();
    }

    private Correspondant versCorrespondant(String identifiant, RoleCorrespondant role,
                                            Set<String> enLigne) {
        // Le métier se complète à l'enrichissement, une fois les profils et le référentiel chargés.
        return new Correspondant(identifiant, identifiant, role.name(), role.libelle(), null, null, false,
                enLigne.contains(identifiant));
    }
}
