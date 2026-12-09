package ca.vinaitsolution.telesoin.application;

import ca.vinaitsolution.telesoin.application.communication.MessagerieAvecLUsager;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.communication.EchangerDesMessages;
import ca.vinaitsolution.telesoin.application.communication.PasserUnAppel;
import ca.vinaitsolution.telesoin.application.education.GererLeContenuEducatif;
import ca.vinaitsolution.telesoin.application.interpretation.ConsulterLesSyntheses;
import ca.vinaitsolution.telesoin.application.sante.TenirLeProfilMedicamenteux;
import ca.vinaitsolution.telesoin.application.sante.TenirLesAllergies;
import ca.vinaitsolution.telesoin.application.sante.TenirLesConsultations;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le dossier ne s'ouvre à personne sans titre.
 *
 * <p>Pendant de {@link DefenseEnProfondeurTest}, pour l'autre barrière. Celle-ci ne vérifie pas
 * l'établissement mais le <strong>titre d'accès</strong> : être l'usager lui-même, porter un rôle
 * professionnel habilité, ou bénéficier d'un consentement actif de portée suffisante. Faute des
 * trois, le dossier reste fermé.
 *
 * <p>Ces refus n'étaient éprouvés nulle part, et pour une raison qui se comprend : les tests
 * existants installent toujours un appelant légitime, puisqu'ils vérifient que le geste
 * <em>fonctionne</em>. La garde n'était donc jamais atteinte — un cas d'utilisation qui aurait perdu
 * son appel à {@code AccesAuDossier.exiger} aurait continué de passer tous les tests.
 *
 * <p>L'appelant est ici un <strong>proche aidant sans consentement</strong> : le cas limite exact.
 * Il n'est pas un intrus — l'application le connaît, il a une session valide — et il n'a pourtant
 * aucun droit sur ce dossier-là. C'est la situation où une garde manquante ne se voit pas.
 */
@DisplayName("Aucun titre d'accès au dossier")
class AucunTitreDAccesTest {

    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final Instant MAINTENANT = Instant.parse("2026-08-24T12:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, ZoneOffset.UTC);

    /** Un proche connu de la plateforme, mais qu'aucun consentement ne rattache à cet usager. */
    private static final ContexteAutorisation PROCHE_SANS_CONSENTEMENT =
            new ContexteAutorisation("proche.sans.titre", CAPITALE, Set.of(),
                    Set.of(Role.ROLE_TS_PROCHE));

    private DepotsEnMemoire.Consentements consentements;

    @BeforeEach
    void preparer() {
        // Volontairement vide : c'est l'absence de consentement qui est le sujet.
        consentements = new DepotsEnMemoire.Consentements();
    }

    @Test
    @DisplayName("le volet allergique lui est fermé")
    void allergies() {
        TenirLesAllergies allergies = new TenirLesAllergies(new DepotsEnMemoire.Allergies(),
                PorteesDEssai.duDossier(consentements, HORLOGE), new ReferentielsDEssai().consultation(), HORLOGE);

        assertThatThrownBy(() -> allergies.consulter(PROCHE_SANS_CONSENTEMENT, USAGER))
                .isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("Aucun titre");
    }

    @Test
    @DisplayName("le profil médicamenteux lui est fermé")
    void medication() {
        /*
         * Le profil médicamenteux est la pièce la plus sensible du dossier : il dit ce qu'une
         * personne prend, donc ce dont elle souffre. Un proche que l'usager n'a pas désigné n'y a
         * pas accès, même s'il est bel et bien proche de quelqu'un d'autre.
         */
        TenirLeProfilMedicamenteux medication = new TenirLeProfilMedicamenteux(new TenirLeProfilMedicamenteux.Sources(
                new DepotsEnMemoire.Medication(), new DepotsEnMemoire.Allergies(),
                new DepotsEnMemoire.Produits(), PorteesDEssai.duDossier(consentements, HORLOGE), new ReferentielsDEssai().consultation()), HORLOGE);

        assertThatThrownBy(() -> medication.consulter(PROCHE_SANS_CONSENTEMENT, USAGER))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("les consultations lui sont fermées")
    void consultations() {
        TenirLesConsultations consultations = new TenirLesConsultations(new TenirLesConsultations.Sources(
                new DepotsEnMemoire.Consultations(), new DepotsEnMemoire.Problemes(),
                new DepotsEnMemoire.Medication(), new DepotsEnMemoire.Allergies(),
                PorteesDEssai.duDossier(consentements, HORLOGE), new ReferentielsDEssai().consultation()), HORLOGE);

        assertThatThrownBy(() -> consultations.consulter(PROCHE_SANS_CONSENTEMENT, USAGER))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("les synthèses d'aide à l'interprétation lui sont fermées, par les trois chemins")
    void syntheses() {
        /*
         * Trois portes vers la même donnée : la liste d'un usager, une synthèse par son
         * identifiant, et les extraits destinés à l'usager. Fermer deux portes sur trois ne ferme
         * rien — d'où les trois assertions plutôt qu'une.
         */
        ConsulterLesSyntheses syntheses = new ConsulterLesSyntheses(new DepotsEnMemoire.Syntheses(),
                PorteesDEssai.duDossier(consentements, HORLOGE), HORLOGE);

        assertThatThrownBy(() -> syntheses.deLUsager(PROCHE_SANS_CONSENTEMENT, USAGER, 10))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> syntheses.pourLUsager(PROCHE_SANS_CONSENTEMENT, USAGER, 10))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> syntheses.enAttenteDeRevue(PROCHE_SANS_CONSENTEMENT, 10))
                .as("la file de revue est un geste professionnel, pas une lecture de proche")
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("un usager n'ouvre pas le dossier d'un autre usager")
    void usagerTiers() {
        /*
         * L'usager est le seul à disposer d'un titre sans consentement, et seulement sur le sien.
         * La règle compare son identifiant de session à celui du dossier : sans cette comparaison,
         * porter le rôle « usager » suffirait à ouvrir les quatre cents dossiers.
         */
        ContexteAutorisation autreUsager = new ContexteAutorisation(UUID.randomUUID().toString(),
                CAPITALE, Set.of(), Set.of(Role.ROLE_TS_USAGER));

        TenirLesAllergies allergies = new TenirLesAllergies(new DepotsEnMemoire.Allergies(),
                PorteesDEssai.duDossier(consentements, HORLOGE), new ReferentielsDEssai().consultation(), HORLOGE);

        assertThatThrownBy(() -> allergies.consulter(autreUsager, USAGER))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("les appels en cours de l'usager ne lui sont pas montrés, et il n'en rejoint aucun")
    void appels() {
        /*
         * Entrer dans un appel vidéo est le geste le plus intrusif de la plateforme : il ouvre le
         * domicile d'une personne, en temps réel. La liste des appels en cours est protégée par la
         * même garde que l'entrée elle-même — savoir qu'un appel a lieu chez quelqu'un est déjà une
         * information sur lui.
         */
        PasserUnAppel appels = new PasserUnAppel(new PasserUnAppel.Sources(new DepotsEnMemoire.Appels(),
                PorteesDEssai.duDossier(consentements, HORLOGE), new DepotsEnMemoire.JetonsMedia(), new ReferentielsDEssai().consultation()), HORLOGE);

        assertThatThrownBy(() -> appels.appelsOuvertsDe(PROCHE_SANS_CONSENTEMENT, USAGER))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("il ne marque lu ni un message ni une fiche éducative qui ne le concernent pas")
    void marquagesRefuses() {
        /*
         * Marquer lu paraît anodin — c'est une écriture minuscule. Elle efface pourtant un
         * indicateur que l'équipe surveille : une fiche que l'usagère n'a jamais ouverte
         * apparaîtrait comme lue, et personne ne relancerait.
         */
        DepotsEnMemoire.Communication communication = new DepotsEnMemoire.Communication();
        DepotsEnMemoire.Education education = new DepotsEnMemoire.Education();

        assertThatThrownBy(() -> new EchangerDesMessages(new EchangerDesMessages.Sources(communication,
                new DepotsEnMemoire.Episodes(), (contexte, auteurs) -> Map.of()), PorteesDEssai.duDossier(consentements, HORLOGE), HORLOGE,
                new MessagerieAvecLUsager((contexte, fonctionnalite) -> true))
                .marquerLu(PROCHE_SANS_CONSENTEMENT, UUID.randomUUID()))
                .isInstanceOf(RuntimeException.class);

        assertThatThrownBy(() -> new GererLeContenuEducatif(education, PorteesDEssai.duDossier(consentements, HORLOGE), HORLOGE)
                .marquerLue(PROCHE_SANS_CONSENTEMENT, UUID.randomUUID().toString()))
                .isInstanceOf(RuntimeException.class);
    }
}
