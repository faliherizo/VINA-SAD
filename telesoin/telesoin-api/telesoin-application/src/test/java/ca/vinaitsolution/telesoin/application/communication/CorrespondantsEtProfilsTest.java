package ca.vinaitsolution.telesoin.application.communication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.application.profil.GererMonProfil;
import ca.vinaitsolution.telesoin.domain.communication.RegistreDePresence;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Correspondants d'un dossier, et profils des personnes qui y figurent.
 *
 * <p>Deux propriétés se jouent ici, et aucune n'est cosmétique :
 *
 * <ul>
 *   <li><strong>la liste ne révèle rien de plus que le dossier.</strong> Elle est régie par la même
 *       règle d'accès : un tiers sans consentement ne doit pas apprendre qui s'occupe de l'usager,
 *       ni que quelqu'un s'en occupe ;</li>
 *   <li><strong>le profil n'autorise rien.</strong> Il est modifiable par son titulaire ; s'il
 *       décidait d'un droit, se déclarer médecin en donnerait un.</li>
 * </ul>
 */
@DisplayName("Correspondants et profils")
class CorrespondantsEtProfilsTest {

    private static final IdentifiantEtablissement CAPITALE = new IdentifiantEtablissement("SQ-CN");
    private static final IdentifiantEtablissement AUTRE = new IdentifiantEtablissement("SQ-AT");
    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEquipe EQUIPE = new IdentifiantEquipe(UUID.randomUUID());
    private static final Instant MAINTENANT = Instant.parse("2026-08-18T12:00:00Z");

    private final Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private DepotsEnMemoire.Episodes episodes;
    private DepotsEnMemoire.Consentements consentements;
    private OrganisationEnMemoire organisation;
    private ProfilsEnMemoire profils;
    private PresenceSimulee presences;
    private ConsulterLesCorrespondants correspondants;
    private GererMonProfil gererMonProfil;
    private ReferentielsDEssai referentiels;

    @BeforeEach
    void preparer() {
        episodes = new DepotsEnMemoire.Episodes();
        consentements = new DepotsEnMemoire.Consentements();
        organisation = new OrganisationEnMemoire();
        profils = new ProfilsEnMemoire();
        presences = new PresenceSimulee();
        referentiels = new ReferentielsDEssai();
        correspondants = new ConsulterLesCorrespondants(new ConsulterLesCorrespondants.Sources(episodes,
                organisation, consentements, presences, profils, referentiels.consultation()), horloge);
        gererMonProfil = new GererMonProfil(profils, referentiels.consultation(), horloge);

        organisation.equipes.add(Equipe.constituer(EQUIPE, CAPITALE, "CLSC-NORD",
                "Soutien à domicile", Set.of("inf.tremblay", "dr.gagnon")));
        episodes.enregistrer(EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, CAPITALE, "MPOC", 1, EQUIPE),
                MAINTENANT.minusSeconds(86_400), "agent.inscription"));
    }

    private IdentifiantValeur metier(IdentifiantEtablissement etablissement, String code) {
        return new IdentifiantValeur(referentiels.profession(etablissement, code));
    }

    private ContexteAutorisation contexte(String utilisateur, Role... roles) {
        return new ContexteAutorisation(utilisateur, CAPITALE, Set.of(), Set.of(roles));
    }

    private void accorderAuProche() {
        consentements.enregistrer(Consentement.accorder(USAGER, CAPITALE,
                new Consentement.Beneficiaire("proche.demonstration", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                        PorteeConsentement.soutienComplet()),
                MAINTENANT.minusSeconds(3600), "inf.tremblay"));
    }

    @Nested
    @DisplayName("Qui figure dans la liste")
    class Composition {

        @Test
        @DisplayName("l'usager voit son équipe de soins")
        void lUsagerVoitSonEquipe() {
            List<ConsulterLesCorrespondants.Correspondant> liste =
                    correspondants.executer(contexte(USAGER.toString(), Role.ROLE_TS_USAGER), USAGER);

            assertThat(liste).extracting(ConsulterLesCorrespondants.Correspondant::identifiant)
                    .containsExactlyInAnyOrder("inf.tremblay", "dr.gagnon");
        }

        @Test
        @DisplayName("ne se montre jamais à soi-même")
        void jamaisSoiMeme() {
            List<ConsulterLesCorrespondants.Correspondant> liste = correspondants.executer(
                    contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT), USAGER);

            assertThat(liste).extracting(ConsulterLesCorrespondants.Correspondant::identifiant)
                    .doesNotContain("inf.tremblay")
                    .contains(USAGER.toString(), "dr.gagnon");
        }

        @Test
        @DisplayName("montre le proche consenti à l'équipe")
        void procheConsenti() {
            accorderAuProche();

            List<ConsulterLesCorrespondants.Correspondant> liste = correspondants.executer(
                    contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT), USAGER);

            assertThat(liste).extracting(ConsulterLesCorrespondants.Correspondant::identifiant)
                    .contains("proche.demonstration");
        }

        @Test
        @DisplayName("chaque tiers est titré selon l'attribut de son type, y compris un type créé par l'établissement")
        void titreSelonLeType() {
            accorderAuProche();
            UUID ressourceDeTypeFamilial = referentiels.ajouter(CAPITALE,
                    Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE, "RTF", "Ressource de type familial",
                    Map.of(Consentement.TITRE_DU_CORRESPONDANT, Consentement.TITRE_MILIEU_DE_VIE));
            for (var tiers : Map.of("rpa.soleil", TypesDeBeneficiaireDEssai.PERSONNEL_MILIEU_VIE,
                    "rtf.lacroix", new IdentifiantValeur(ressourceDeTypeFamilial)).entrySet()) {
                consentements.enregistrer(Consentement.accorder(USAGER, CAPITALE,
                        new Consentement.Beneficiaire(tiers.getKey(), tiers.getValue(),
                                PorteeConsentement.consultationSeule()),
                        MAINTENANT.minusSeconds(3600), "inf.tremblay"));
            }

            List<ConsulterLesCorrespondants.Correspondant> liste = correspondants.executer(
                    contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT), USAGER);

            assertThat(liste).filteredOn(correspondant -> !correspondant.role().equals("EQUIPE_DE_SOINS")
                            && !correspondant.role().equals("USAGER"))
                    .extracting(ConsulterLesCorrespondants.Correspondant::identifiant,
                            ConsulterLesCorrespondants.Correspondant::role)
                    .containsExactlyInAnyOrder(
                            org.assertj.core.groups.Tuple.tuple("proche.demonstration", "PROCHE_AIDANT"),
                            org.assertj.core.groups.Tuple.tuple("rpa.soleil", "MILIEU_DE_VIE"),
                            org.assertj.core.groups.Tuple.tuple("rtf.lacroix", "MILIEU_DE_VIE"));
        }

        @Test
        @DisplayName("un consentement révoqué disparaît immédiatement de la liste")
        void consentementRevoque() {
            accorderAuProche();
            Consentement consentement = consentements.contenu.getFirst();
            consentement.revoquer("Retiré", MAINTENANT.minusSeconds(60));
            consentements.enregistrer(consentement);

            List<ConsulterLesCorrespondants.Correspondant> liste = correspondants.executer(
                    contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT), USAGER);

            // Même exigence que pour l'accès au dossier : un accès retiré produit un effet
            // immédiat, sans attendre l'expiration d'une session.
            assertThat(liste).extracting(ConsulterLesCorrespondants.Correspondant::identifiant)
                    .doesNotContain("proche.demonstration");
        }

        @Test
        @DisplayName("un tiers sans consentement n'apprend pas qui suit l'usager")
        void tiersSansTitre() {
            assertThatThrownBy(() -> correspondants.executer(
                    contexte("proche.sans.titre", Role.ROLE_TS_PROCHE), USAGER))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("un proche ne se voit pas offrir d'appeler les autres proches")
        void procheNeVoitPasLesAutresProches() {
            accorderAuProche();

            List<ConsulterLesCorrespondants.Correspondant> liste = correspondants.executer(
                    contexte("proche.demonstration", Role.ROLE_TS_PROCHE), USAGER);

            // Le lien qui l'autorise le lie à l'usager, non au reste de son entourage.
            assertThat(liste).extracting(ConsulterLesCorrespondants.Correspondant::role)
                    .doesNotContain("PROCHE_AIDANT");
        }

        @Test
        @DisplayName("sans équipe responsable, la liste ne s'invente pas de soignants")
        void episodeSansEquipe() {
            DepotsEnMemoire.Episodes sansEquipe = new DepotsEnMemoire.Episodes();
            sansEquipe.enregistrer(EpisodeSuivi.activer(
                    new OuvertureEpisode(USAGER, CAPITALE, "MPOC", 1, null),
                    MAINTENANT.minusSeconds(86_400), "agent.inscription"));

            List<ConsulterLesCorrespondants.Correspondant> liste =
                    new ConsulterLesCorrespondants(new ConsulterLesCorrespondants.Sources(sansEquipe,
                            organisation, consentements, presences, profils, referentiels.consultation()), horloge)
                            .executer(contexte(USAGER.toString(), Role.ROLE_TS_USAGER), USAGER);

            assertThat(liste).isEmpty();
        }
    }

    @Nested
    @DisplayName("Ce que la liste montre de chacun")
    class Presentation {

        @Test
        @DisplayName("reprend le nom et le métier déclarés au profil")
        void profilRepris() {
            ProfilUtilisateur profil = ProfilUtilisateur.parDefaut("inf.tremblay", CAPITALE);
            profil.decrire("Julie Tremblay", metier(CAPITALE, "INFIRMIERE"), null, MAINTENANT);
            profils.enregistrer(profil);

            List<ConsulterLesCorrespondants.Correspondant> liste =
                    correspondants.executer(contexte(USAGER.toString(), Role.ROLE_TS_USAGER), USAGER);

            assertThat(liste)
                    .filteredOn(personne -> personne.identifiant().equals("inf.tremblay"))
                    .singleElement()
                    .satisfies(personne -> {
                        assertThat(personne.nomAffichage()).isEqualTo("Julie Tremblay");
                        assertThat(personne.libelleProfession()).contains("Infirmière");
                        assertThat(personne.profession())
                                .isEqualTo(referentiels.profession(CAPITALE, "INFIRMIERE").toString());
                    });
        }

        @Test
        @DisplayName("garde l'identifiant tant qu'aucun profil n'est renseigné")
        void sansProfil() {
            List<ConsulterLesCorrespondants.Correspondant> liste =
                    correspondants.executer(contexte(USAGER.toString(), Role.ROLE_TS_USAGER), USAGER);

            // Inventer un nom produirait des « Dr Gagnon » là où la personne s'appelle autrement,
            // et un usager qui appelle se fie à ce nom.
            assertThat(liste)
                    .filteredOn(personne -> personne.identifiant().equals("dr.gagnon"))
                    .singleElement()
                    .satisfies(personne -> {
                        assertThat(personne.nomAffichage()).isEqualTo("dr.gagnon");
                        // Le métier est la valeur générique de l'établissement, choisie par attribut.
                        assertThat(personne.libelleProfession()).isEqualTo("Autre");
                        assertThat(personne.profession())
                                .isEqualTo(referentiels.profession(CAPITALE, "AUTRE").toString());
                    });
        }

        @Test
        @DisplayName("sans valeur générique active, ne prête aucun métier à qui n'a pas de profil")
        void sansGenerique() {
            referentiels.desactiver(CAPITALE, ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION,
                    referentiels.profession(CAPITALE, "AUTRE"));

            List<ConsulterLesCorrespondants.Correspondant> liste =
                    correspondants.executer(contexte(USAGER.toString(), Role.ROLE_TS_USAGER), USAGER);

            assertThat(liste)
                    .filteredOn(personne -> personne.identifiant().equals("dr.gagnon"))
                    .singleElement()
                    .satisfies(personne -> {
                        assertThat(personne.profession()).isNull();
                        assertThat(personne.libelleProfession()).isNull();
                    });
        }

        @Test
        @DisplayName("signale qui est connecté")
        void presence() {
            presences.connectes.add("inf.tremblay");

            List<ConsulterLesCorrespondants.Correspondant> liste =
                    correspondants.executer(contexte(USAGER.toString(), Role.ROLE_TS_USAGER), USAGER);

            assertThat(liste)
                    .filteredOn(ConsulterLesCorrespondants.Correspondant::enLigne)
                    .extracting(ConsulterLesCorrespondants.Correspondant::identifiant)
                    .containsExactly("inf.tremblay");
        }
    }

    @Nested
    @DisplayName("Mon profil")
    class MonProfil {

        @Test
        @DisplayName("part de l'identifiant, puis retient ce qu'on déclare")
        void decrire() {
            ContexteAutorisation moi = contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT);
            assertThat(gererMonProfil.monProfil(moi).nomAffichage()).isEqualTo("inf.tremblay");

            assertThat(gererMonProfil.monProfil(moi).libelleProfession()).isEqualTo("Autre");

            gererMonProfil.decrire(moi, new GererMonProfil.Description("Julie Tremblay",
                    referentiels.profession(CAPITALE, "INFIRMIERE"), "soins à domicile"));

            GererMonProfil.VueProfil vue = gererMonProfil.monProfil(moi);
            assertThat(vue.nomAffichage()).isEqualTo("Julie Tremblay");
            assertThat(vue.profession()).isEqualTo(referentiels.profession(CAPITALE, "INFIRMIERE").toString());
            assertThat(vue.libelleProfession()).isEqualTo("Infirmière ou infirmier — soins à domicile");
            assertThat(vue.precisionProfession()).isEqualTo("soins à domicile");
            assertThat(vue.modifieA()).isEqualTo(MAINTENANT);
        }

        @Test
        @DisplayName("un métier créé par l'établissement se choisit, et l'attribut générique y décide de l'affichage")
        void metierCreeParLEtablissement() {
            ContexteAutorisation moi = contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT);
            UUID nonPrecise = referentiels.ajouter(CAPITALE, ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION,
                    "NON_PRECISE", "Non précisé", Map.of(ProfilUtilisateur.ATTRIBUT_GENERIQUE, "true"));

            gererMonProfil.decrire(moi, new GererMonProfil.Description("Camille Roy", nonPrecise,
                    "Agente de planification"));

            assertThat(gererMonProfil.monProfil(moi).libelleProfession()).isEqualTo("Agente de planification");
        }

        @Test
        @DisplayName("un métier désactivé ne se choisit plus, mais se relit sur le profil qui le porte")
        void metierDesactive() {
            ContexteAutorisation moi = contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT);
            UUID medecin = referentiels.profession(CAPITALE, "MEDECIN");
            gererMonProfil.decrire(moi, new GererMonProfil.Description("Dre Gagnon", medecin, null));

            referentiels.desactiver(CAPITALE, ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION, medecin);

            assertThat(gererMonProfil.monProfil(moi).libelleProfession()).isEqualTo("Médecin");
            assertThatThrownBy(() -> gererMonProfil.decrire(moi,
                    new GererMonProfil.Description("Dre Gagnon", medecin, null)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("désactivée");
            assertThatThrownBy(() -> gererMonProfil.decrire(moi,
                    new GererMonProfil.Description("Dre Gagnon", null, null)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("obligatoire");
        }

        @Test
        @DisplayName("dépose puis retire une photo")
        void photo() {
            ContexteAutorisation moi = contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT);

            gererMonProfil.deposerLaPhoto(moi, new byte[] {1, 2, 3}, "image/png");
            assertThat(gererMonProfil.monProfil(moi).avecPhoto()).isTrue();
            assertThat(gererMonProfil.photoDe(moi, "inf.tremblay")).isPresent();

            gererMonProfil.retirerLaPhoto(moi);
            assertThat(gererMonProfil.monProfil(moi).avecPhoto()).isFalse();
            assertThat(gererMonProfil.photoDe(moi, "inf.tremblay")).isEmpty();
        }

        @Test
        @DisplayName("un profil sans personne désignée est introuvable, pas un profil vide")
        void personneNonDesignee() {
            ContexteAutorisation intervenante = contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT);

            assertThatThrownBy(() -> gererMonProfil.profilDe(intervenante, " "))
                    .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable.class);
            assertThatThrownBy(() -> gererMonProfil.profilDe(intervenante, null))
                    .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("ne franchit pas la frontière d'un établissement")
        void cloisonnement() {
            ProfilUtilisateur ailleurs = ProfilUtilisateur.parDefaut("inf.ailleurs", AUTRE);
            ailleurs.decrire("Infirmière d'ailleurs", metier(AUTRE, "INFIRMIERE"), null, MAINTENANT);
            profils.enregistrer(ailleurs);

            GererMonProfil.VueProfil vue = gererMonProfil.profilDe(
                    contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT), "inf.ailleurs");

            // Un profil n'est pas une donnée clinique, mais la liste du personnel d'un
            // établissement voisin n'a pas à être lisible pour autant : le profil par défaut est
            // rendu, jamais celui de l'autre établissement.
            assertThat(vue.nomAffichage()).isEqualTo("inf.ailleurs");
            assertThat(vue.profession()).isEqualTo(referentiels.profession(CAPITALE, "AUTRE").toString());
        }

        @Test
        @DisplayName("la photo d'une personne d'un autre établissement n'est pas servie")
        void photoCloisonnee() {
            ProfilUtilisateur ailleurs = ProfilUtilisateur.parDefaut("inf.ailleurs", AUTRE);
            ailleurs.deposerLaPhoto(
                    new ProfilUtilisateur.Photo(new byte[] {9}, "image/png", MAINTENANT), MAINTENANT);
            profils.enregistrer(ailleurs);

            assertThat(gererMonProfil.photoDe(
                    contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT), "inf.ailleurs")).isEmpty();
        }
    }

    /** Présence pilotée par le test : la vraie vient des connexions temps réel. */
    private static final class PresenceSimulee implements RegistreDePresence {

        private final Set<String> connectes = new HashSet<>();

        @Override
        public boolean estEnLigne(String identifiantUtilisateur) {
            return connectes.contains(identifiantUtilisateur);
        }

        @Override
        public Set<String> enLigne() {
            return Set.copyOf(connectes);
        }
    }

    /** Profils en mémoire, cloisonnés par établissement comme l'adaptateur réel. */
    private static final class ProfilsEnMemoire implements DepotProfils {

        private final List<ProfilUtilisateur> contenu = new ArrayList<>();

        /**
         * Copié à l'écriture et à la lecture.
         *
         * <p>Un profil se fait renommer, changer de profession et déposer ou retirer sa photo.
         * Rendre la référence stockée faisait paraître ces gestes accomplis sans écriture : la
         * personne verrait sa photo disparaître à l'écran et la retrouverait au rechargement.
         */
        private static ProfilUtilisateur copie(ProfilUtilisateur profil) {
            return ProfilUtilisateur.reconstituer(profil.identifiantUtilisateur(),
                    profil.etablissement(), profil.nomAffichage(), profil.profession().orElse(null),
                    profil.precisionProfession().orElse(null), profil.photo().orElse(null),
                    profil.modifieA().orElse(null));
        }

        @Override
        public void enregistrer(ProfilUtilisateur profil) {
            contenu.removeIf(existant -> existant.identifiantUtilisateur()
                    .equals(profil.identifiantUtilisateur()));
            contenu.add(copie(profil));
        }

        @Override
        public Optional<ProfilUtilisateur> parIdentifiant(String identifiantUtilisateur,
                                                          IdentifiantEtablissement etablissement) {
            return contenu.stream()
                    .filter(profil -> profil.identifiantUtilisateur().equals(identifiantUtilisateur))
                    .filter(profil -> profil.etablissement().equals(etablissement))
                    .findFirst()
                    .map(ProfilsEnMemoire::copie);
        }

        @Override
        public List<ProfilUtilisateur> parIdentifiants(Collection<String> identifiants,
                                                       IdentifiantEtablissement etablissement) {
            return contenu.stream()
                    .filter(profil -> identifiants.contains(profil.identifiantUtilisateur()))
                    .filter(profil -> profil.etablissement().equals(etablissement))
                    .toList();
        }
    }

    /** Organisation minimale : seules les équipes servent ici. */
    private static final class OrganisationEnMemoire implements DepotOrganisation {

        private final List<Equipe> equipes = new ArrayList<>();

        @Override
        public void enregistrerTerritoire(Territoire territoire) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void enregistrerPointDeService(PointDeService pointDeService) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void enregistrerEquipe(Equipe equipe) {
            equipes.add(equipe);
        }

        @Override
        public List<Territoire> territoires(ContexteAutorisation contexte) {
            return List.of();
        }

        @Override
        public List<PointDeService> pointsDeService(ContexteAutorisation contexte,
                                                    String codeTerritoire) {
            return List.of();
        }

        @Override
        public List<Equipe> equipes(ContexteAutorisation contexte, String codePointDeService) {
            return List.copyOf(equipes);
        }

        @Override
        public List<Equipe> equipesDe(ContexteAutorisation contexte, String identifiantUtilisateur) {
            return equipes.stream().filter(equipe -> equipe.compte(identifiantUtilisateur)).toList();
        }

        @Override
        public Optional<Equipe> equipe(ContexteAutorisation contexte, IdentifiantEquipe identifiant) {
            return equipes.stream()
                    .filter(equipe -> equipe.identifiant().equals(identifiant))
                    .findFirst();
        }

        @Override
        public Optional<Territoire> territoire(ContexteAutorisation contexte, String code) {
            return Optional.empty();
        }

        @Override
        public Optional<PointDeService> pointDeService(ContexteAutorisation contexte, String code) {
            return Optional.empty();
        }
    }
}
