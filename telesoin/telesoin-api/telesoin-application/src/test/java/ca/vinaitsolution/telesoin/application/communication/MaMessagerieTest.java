package ca.vinaitsolution.telesoin.application.communication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.domain.communication.Conversation;
import ca.vinaitsolution.telesoin.domain.communication.DepotCommunication;
import ca.vinaitsolution.telesoin.domain.communication.EnvoiNotification;
import ca.vinaitsolution.telesoin.domain.communication.Message;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.plateforme.FonctionnaliteNonOfferte;
import ca.vinaitsolution.telesoin.domain.plateforme.OffreDesFonctionnalites;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Ma messagerie — ce que chacun y voit, et ce qu'il n'y voit pas.
 *
 * <p>Le filtrage par titre est ici, dans le cas d'utilisation, et non dans la requête SQL : c'est
 * une décision consignée (AD-37), et ces essais sont ce qui la rend tenable. Une habilitation qui
 * vit dans une clause {@code where} ne s'éprouve qu'avec une base de données, donc rarement, donc
 * jamais.
 *
 * <p>Le dépôt rend délibérément <strong>plus</strong> de fils que le lecteur n'a le droit d'en lire.
 * Un double qui filtrerait lui-même ne prouverait rien : il vérifierait sa propre complaisance.
 */
class MaMessagerieTest {

    private static final IdentifiantEtablissement CAPITALE =
            new IdentifiantEtablissement("CIUSSS-CAPITALE");
    private static final IdentifiantEtablissement ESTRIE = new IdentifiantEtablissement("CIUSSS-ESTRIE");
    private static final IdentifiantUsager LOUISE =
            new IdentifiantUsager(UUID.fromString("11111111-1111-4111-8111-111111111111"));
    private static final IdentifiantUsager ROGER =
            new IdentifiantUsager(UUID.fromString("22222222-2222-4222-8222-222222222222"));
    private static final Instant MAINTENANT = Instant.parse("2026-08-20T14:30:00Z");

    private final Communications communications = new Communications();
    private final DepotsEnMemoire.Consentements consentements = new DepotsEnMemoire.Consentements();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();

    private ConsulterMaMessagerie messagerie;
    /** US-567 : vrai quand l'exploitation a retiré la messagerie avec l'usager à l'établissement. */
    private boolean retiree;
    private final OffreDesFonctionnalites offre = (contexte, fonctionnalite) -> !retiree;
    /** Les auteurs dont un nom a été demandé, demande par demande. */
    private final List<java.util.Set<String>> nomsDemandes = new ArrayList<>();
    private final NomsDesAuteurs noms = (contexte, auteurs) -> {
        nomsDemandes.add(auteurs);
        return java.util.Map.of("inf.tremblay", "Marie Tremblay");
    };

    @BeforeEach
    void preparer() {
        messagerie = new ConsulterMaMessagerie(new ConsulterMaMessagerie.Sources(communications, consentements, usagers, noms),
                new ca.vinaitsolution.telesoin.application.organisation.PorteeDesEquipes(
                        new DepotsEnMemoire.Organisation()), Clock.fixed(MAINTENANT, ZoneOffset.UTC),
                new MessagerieAvecLUsager(offre));

        inscrire(LOUISE, "TREL48531216", "Tremblay", "Louise");
        inscrire(ROGER, "GAGR52061214", "Gagnon", "Roger");

        communications.contenu.add(new Conversation(LOUISE, 2, MAINTENANT.minusSeconds(600),
                "louise.tremblay", "Oui, 71,4 kg ce matin."));
        communications.contenu.add(new Conversation(ROGER, 0, MAINTENANT.minusSeconds(7200),
                "inf.tremblay", "Bonjour monsieur Gagnon."));
    }

    private void inscrire(IdentifiantUsager identifiant, String nam, String nom, String prenom) {
        usagers.enregistrer(Usager.reconstituer(identifiant, CAPITALE,
                new Usager.Identite(new NumeroAssuranceMaladie(nam), nom, prenom,
                        LocalDate.of(1948, 3, 12), "418-555-0148", null),
                SourceUsager.DOSSIER_CLINIQUE, MAINTENANT.minus(Duration.ofDays(40)),
                "agent.inscription", null));
    }

    private ContexteAutorisation contexte(String utilisateur, Role... roles) {
        return new ContexteAutorisation(utilisateur, CAPITALE, java.util.Set.of(),
                java.util.Set.of(roles));
    }

    private void accorderAuProche(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                                  Instant accordeA) {
        consentements.enregistrer(Consentement.accorder(usager, etablissement,
                new Consentement.Beneficiaire("proche.demonstration", TypesDeBeneficiaireDEssai.PROCHE_AIDANT,
                        PorteeConsentement.soutienComplet()),
                accordeA, "inf.tremblay"));
    }

    @Nested
    @DisplayName("Qui a une messagerie, et qui n'en a pas")
    class Titre {

        @Test
        @DisplayName("le magasinier n'en a pas — et le refus est explicite, non une liste vide")
        void refuseLeMagasinier() {
            assertThatThrownBy(() -> messagerie.executer(
                    contexte("magasinier.demonstration", Role.ROLE_TS_PARC)))
                    .isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("Aucune messagerie");
        }

        @Test
        @DisplayName("l'intervenante voit les fils de son établissement")
        void ouvreALIntervenante() {
            ConsulterMaMessagerie.Resume resume =
                    messagerie.executer(contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT));

            assertThat(resume.conversations()).hasSize(2);
            assertThat(resume.messagesNonLus()).isEqualTo(2);
            assertThat(resume.conversationsAvecDuNonLu()).isEqualTo(1);
        }

        @Test
        @DisplayName("US-567 : messagerie avec l'usager retirée — l'usager et le proche n'en ont plus, l'équipe si")
        void messagerieAvecLUsagerRetiree() {
            retiree = true;

            assertThatThrownBy(() -> messagerie.executer(contexte(LOUISE.toString(), Role.ROLE_TS_USAGER)))
                    .isInstanceOf(FonctionnaliteNonOfferte.class);
            assertThatThrownBy(() -> messagerie.executer(contexte("proche.demonstration", Role.ROLE_TS_PROCHE)))
                    .isInstanceOf(FonctionnaliteNonOfferte.class);
            assertThat(messagerie.executer(contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT)).conversations())
                    .hasSize(2);
        }

        @Test
        @DisplayName("le pilote clinique lit les fils : il mesure la charge de son service")
        void ouvreAuPilotage() {
            assertThat(messagerie.executer(contexte("pilote.demonstration", Role.ROLE_TS_PILOTAGE))
                    .conversations()).hasSize(2);
        }
    }

    @Nested
    @DisplayName("Ce que l'usager voit de sa propre messagerie")
    class VueDeLUsager {

        @Test
        @DisplayName("son fil, et rien de celui d'un autre")
        void neVoitQueSonFil() {
            ConsulterMaMessagerie.Resume resume =
                    messagerie.executer(contexte(LOUISE.toString(), Role.ROLE_TS_USAGER));

            assertThat(resume.conversations())
                    .extracting(ConsulterMaMessagerie.VueConversation::usager)
                    .containsExactly(LOUISE.toString());
        }

        @Test
        @DisplayName("le compte ne retient que ce qui lui est lisible")
        void neCompteQueLeLisible() {
            // Le dépôt a rendu deux fils, dont un qui ne la regarde pas. Additionner avant de
            // filtrer afficherait une pastille pour des messages qu'elle ne pourra jamais ouvrir.
            communications.contenu.add(new Conversation(ROGER, 5, MAINTENANT, "inf.tremblay", "x"));

            assertThat(messagerie.executer(contexte(LOUISE.toString(), Role.ROLE_TS_USAGER))
                    .messagesNonLus()).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("Le proche aidant, et la portée de son consentement")
    class VueDuProche {

        @Test
        @DisplayName("il voit le fil de la personne qui l'a autorisé")
        void voitCeQueLeConsentementOuvre() {
            accorderAuProche(LOUISE, CAPITALE, MAINTENANT.minusSeconds(3600));

            assertThat(messagerie.executer(contexte("proche.demonstration", Role.ROLE_TS_PROCHE))
                    .conversations())
                    .extracting(ConsulterMaMessagerie.VueConversation::usager)
                    .containsExactly(LOUISE.toString());
        }

        @Test
        @DisplayName("sans consentement, il ne voit rien — sa messagerie est vide, non refusée")
        void neVoitRienSansConsentement() {
            ConsulterMaMessagerie.Resume resume =
                    messagerie.executer(contexte("proche.demonstration", Role.ROLE_TS_PROCHE));

            assertThat(resume.conversations()).isEmpty();
            assertThat(resume.messagesNonLus()).isZero();
        }

        @Test
        @DisplayName("un consentement d'un autre établissement ne l'ouvre pas ici")
        void ignoreUnConsentementDUnAutreEtablissement() {
            // « dontBeneficie » ne porte pas d'établissement : c'est le cas d'utilisation qui doit
            // recouper. Sans ce recoupement, un proche autorisé en Estrie lirait la Capitale.
            accorderAuProche(LOUISE, ESTRIE, MAINTENANT.minusSeconds(3600));

            assertThat(messagerie.executer(contexte("proche.demonstration", Role.ROLE_TS_PROCHE))
                    .conversations()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Ce que la liste affiche")
    class Affichage {

        @Test
        @DisplayName("les fils portent le nom des personnes, jamais leur identifiant technique")
        void nommeLesPersonnes() {
            assertThat(messagerie.executer(contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT))
                    .conversations())
                    .extracting(ConsulterMaMessagerie.VueConversation::nomAffichage)
                    .containsExactlyInAnyOrder("Tremblay, Louise", "Gagnon, Roger");
        }

        @Test
        @DisplayName("un fil dont la personne a quitté le registre garde un libellé lisible")
        void nommeMemeLInconnu() {
            IdentifiantUsager inconnu = new IdentifiantUsager(UUID.randomUUID());
            communications.contenu.add(new Conversation(inconnu, 1, MAINTENANT, "inf.tremblay", "x"));

            assertThat(messagerie.executer(contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT))
                    .conversations())
                    .extracting(ConsulterMaMessagerie.VueConversation::nomAffichage)
                    .contains("Personne suivie");
        }

        @Test
        @DisplayName("le résumé compte les non-lus et les fils qui en portent, séparément")
        void resumeDesNonLus() {
            /*
             * Deux chiffres, et l'écran s'en sert différemment : le total alimente la pastille, le
             * nombre de fils dit à combien de personnes il faut répondre. Vingt messages non lus
             * dans un seul fil et vingt fils d'un message chacun n'appellent pas la même journée.
             */
            communications.contenu.clear();
            communications.contenu.add(new Conversation(LOUISE, 3, MAINTENANT, "usager", "a"));
            communications.contenu.add(new Conversation(ROGER, 0, MAINTENANT, "inf.tremblay", "b"));

            ConsulterMaMessagerie.Resume resume =
                    messagerie.executer(contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT));

            assertThat(resume.messagesNonLus()).isEqualTo(3);
            assertThat(resume.conversationsAvecDuNonLu())
                    .as("un seul fil en porte, quel que soit le nombre de messages")
                    .isEqualTo(1);
        }

        @Test
        @DisplayName("aucun fil : le registre n'est pas interrogé pour rien")
        void nInterrogePasLeRegistrePourRien() {
            communications.contenu.clear();

            ConsulterMaMessagerie.Resume resume =
                    messagerie.executer(contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT));

            assertThat(resume.conversations()).isEmpty();
            assertThat(usagers.interrogationsParIdentifiants).isZero();
        }

        @Test
        @DisplayName("le dépôt est interrogé avec l'identité du lecteur, non celle d'un dossier")
        void interrogeLeDepotAvecLeLecteur() {
            // Le compte de non-lus est relatif à qui regarde : ses propres messages n'y comptent
            // pas. Passer autre chose que le lecteur ferait apparaître une pastille sur son propre
            // écran, pour un message qu'il vient d'écrire.
            messagerie.executer(contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT));

            assertThat(communications.dernierLecteur).isEqualTo("inf.tremblay");
        }
    }

    /**
     * Dépôt de fils qui ne filtre rien.
     *
     * <p>C'est délibéré : il rend tous les fils, à tout le monde. Si le filtrage par titre venait à
     * disparaître du cas d'utilisation, ces essais le diraient — ce qu'un double prudent tairait.
     */
    @Nested
    @DisplayName("Qui a écrit en dernier")
    class DernierAuteur {

        @Test
        @DisplayName("se lit par son nom, demandé une fois pour toute la liste; sans nom connu, l'identifiant reste")
        void nomme() {
            ConsulterMaMessagerie.Resume resume =
                    messagerie.executer(contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT));

            assertThat(resume.conversations())
                    .extracting(ConsulterMaMessagerie.VueConversation::dernierAuteur,
                            ConsulterMaMessagerie.VueConversation::nomDernierAuteur)
                    .containsExactlyInAnyOrder(
                            org.assertj.core.groups.Tuple.tuple("louise.tremblay", "louise.tremblay"),
                            org.assertj.core.groups.Tuple.tuple("inf.tremblay", "Marie Tremblay"));
            assertThat(nomsDemandes).containsExactly(java.util.Set.of("louise.tremblay", "inf.tremblay"));
        }

        @Test
        @DisplayName("un fil sans auteur retenu n'a pas de nom, et aucune liste vide ne demande de noms")
        void sansAuteur() {
            communications.contenu.clear();
            assertThat(messagerie.executer(contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT)).conversations())
                    .isEmpty();
            assertThat(nomsDemandes).isEmpty();

            communications.contenu.add(new Conversation(LOUISE, 0, MAINTENANT, null, null));
            assertThat(messagerie.executer(contexte("inf.tremblay", Role.ROLE_TS_INTERVENANT)).conversations())
                    .singleElement()
                    .extracting(ConsulterMaMessagerie.VueConversation::nomDernierAuteur)
                    .isNull();
            assertThat(nomsDemandes).isEmpty();
        }
    }

    private static final class Communications implements DepotCommunication {

        private final List<Conversation> contenu = new ArrayList<>();
        private String dernierLecteur;

        @Override
        public List<Conversation> conversations(ContexteAutorisation contexte, String lecteur,
                                                ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture portee,
                                                int limite) {
            dernierLecteur = lecteur;
            return contenu.stream().limit(limite).toList();
        }

        @Override
        public void enregistrerMessage(Message message) {
            throw new UnsupportedOperationException("Hors du champ de ces essais.");
        }

        @Override
        public Page<Message> fil(ContexteAutorisation contexte, IdentifiantUsager usager,
                                 Pagination pagination) {
            throw new UnsupportedOperationException("Hors du champ de ces essais.");
        }

        @Override
        public List<Message> messagesNonLus(ContexteAutorisation contexte, IdentifiantUsager usager) {
            throw new UnsupportedOperationException("Hors du champ de ces essais.");
        }

        @Override
        public Optional<Message> message(ContexteAutorisation contexte, UUID identifiant) {
            throw new UnsupportedOperationException("Hors du champ de ces essais.");
        }

        @Override
        public void consignerEnvoi(EnvoiNotification envoi) {
            throw new UnsupportedOperationException("Hors du champ de ces essais.");
        }

        @Override
        public List<UUID> occurrencesDejaRappelees(IdentifiantUsager usager, Instant depuis) {
            throw new UnsupportedOperationException("Hors du champ de ces essais.");
        }
    }
}
