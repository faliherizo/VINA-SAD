package ca.vinaitsolution.telesoin.application.clientexterne;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.clientexterne.AdministrerLesClientsExternes.CommandeClient;
import ca.vinaitsolution.telesoin.application.clientexterne.AdministrerLesClientsExternes.VueClient;
import ca.vinaitsolution.telesoin.application.clientexterne.AdministrerLesClientsExternes.VueClientsExternes;
import ca.vinaitsolution.telesoin.application.clientexterne.AuthentifierLesClientsExternes.ClientAuthentifie;
import ca.vinaitsolution.telesoin.application.clientexterne.AuthentifierLesClientsExternes.JetonPresente;
import ca.vinaitsolution.telesoin.application.clientexterne.ConsignerLesAppelsExternes.AppelExterne;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.clientexterne.DepotClientsExternes;
import ca.vinaitsolution.telesoin.domain.clientexterne.IdentifiantDeClient;
import ca.vinaitsolution.telesoin.domain.clientexterne.JetonRefuse;
import ca.vinaitsolution.telesoin.domain.clientexterne.ScopeDEchange;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Clients de l'API d'échange externe (critères 8.4 et 19.2, ADR-0096)")
class ClientsExternesApplicationTest {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MIDI = Instant.parse("2026-11-24T17:00:00Z");
    private static final Clock HORLOGE = Clock.fixed(MIDI, ZoneOffset.UTC);
    private static final String LIRE = "telesoin.demandes.lire";
    private static final String DEPOSER = "telesoin.pieces.deposer";

    private final ClientsExternesEnMemoire depot = new ClientsExternesEnMemoire();
    private final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes()
            .avec(compte("svc.alpha", CAPITALE, Role.ROLE_TS_PARTENAIRE))
            .avec(compte("svc.abitibi", ABITIBI, Role.ROLE_TS_PARTENAIRE))
            .avec(compte("inf.a", CAPITALE, Role.ROLE_TS_INTERVENANT))
            .avec(compte("mixte", CAPITALE, Role.ROLE_TS_PARTENAIRE, Role.ROLE_TS_ADMINISTRATION));
    private final Set<String> horsDUsage = new HashSet<>();
    private final AtomicInteger sequence = new AtomicInteger();
    private final AdministrerLesClientsExternes administrer = new AdministrerLesClientsExternes(depot, comptes, HORLOGE,
            () -> new UUID(0, sequence.incrementAndGet()));
    private final AuthentifierLesClientsExternes authentifier = new AuthentifierLesClientsExternes(depot, comptes,
            (identite, etablissement) -> !horsDUsage.contains(identite));

    private static CompteUtilisateur compte(String identifiant, IdentifiantEtablissement etablissement, Role... roles) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, identifiant, etablissement,
                "Service " + identifiant, Set.of(roles), "empreinte", false), MIDI);
    }

    private static ContexteAutorisation admin(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("admin", etablissement, Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION));
    }

    private VueClient alpha(boolean liaison) {
        return administrer.enregistrer(admin(CAPITALE), new CommandeClient(" partenaire-alpha ", "svc.alpha",
                List.of(LIRE, DEPOSER), liaison));
    }

    private static JetonPresente jeton(String client, String... scopes) {
        return new JetonPresente(client, List.of(scopes), Optional.empty(), Optional.empty());
    }

    @Nested
    @DisplayName("Administration")
    class Administration {

        @Test
        @DisplayName("enregistrer un client sous un compte de service partenaire, le lister, le révoquer motif à l'appui")
        void enregistrerListerRevoquer() {
            VueClient enregistre = alpha(true);

            assertThat(enregistre).isEqualTo(new VueClient(new UUID(0, 1).toString(), "partenaire-alpha", "svc.alpha",
                    List.of(LIRE, DEPOSER), true, "admin", MIDI, true, null, null, null));
            VueClientsExternes vue = administrer.lister(admin(CAPITALE));
            assertThat(vue.clients()).containsExactly(enregistre);
            assertThat(vue.scopes()).hasSize(ScopeDEchange.values().length)
                    .first().satisfies(scope -> assertThat(scope.code()).isEqualTo(LIRE));
            assertThat(administrer.lister(admin(ABITIBI)).clients()).isEmpty();

            VueClient revoque = administrer.revoquer(admin(CAPITALE), enregistre.identifiant(), "Contrat terminé");

            assertThat(revoque.actif()).isFalse();
            assertThat(revoque.revoquePar()).isEqualTo("admin");
            assertThat(revoque.revoqueLe()).isEqualTo(MIDI);
            assertThat(revoque.motifDeRevocation()).isEqualTo("Contrat terminé");
            assertThatThrownBy(() -> administrer.revoquer(admin(CAPITALE), enregistre.identifiant(), "encore"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà révoqué");
        }

        @Test
        @DisplayName("refuse sans la permission, et ne révoque pas le client d'un autre établissement")
        void refusParDefaut() {
            VueClient enregistre = alpha(false);
            ContexteAutorisation intervenant = new ContexteAutorisation("inf.a", CAPITALE, Set.of(),
                    Set.of(Role.ROLE_TS_INTERVENANT));

            assertThatThrownBy(() -> administrer.lister(intervenant)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> administrer.enregistrer(intervenant, new CommandeClient("x", "svc.alpha",
                    List.of(LIRE), false))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> administrer.revoquer(intervenant, enregistre.identifiant(), "x"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> administrer.revoquer(admin(ABITIBI), enregistre.identifiant(), "x"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> administrer.revoquer(admin(CAPITALE), "pas-un-uuid", "x"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> administrer.revoquer(admin(CAPITALE), null, "x"))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("le compte de service est de l'établissement et ne porte que le rôle partenaire")
        void compteDeService() {
            assertThatThrownBy(() -> administrer.enregistrer(admin(CAPITALE), new CommandeClient("c1", "inf.a",
                    List.of(LIRE), false))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("rôle partenaire");
            assertThatThrownBy(() -> administrer.enregistrer(admin(CAPITALE), new CommandeClient("c1", "mixte",
                    List.of(LIRE), false))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> administrer.enregistrer(admin(CAPITALE), new CommandeClient("c1", "svc.abitibi",
                    List.of(LIRE), false))).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> administrer.enregistrer(admin(CAPITALE), new CommandeClient("c1", " ",
                    List.of(LIRE), false))).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> administrer.enregistrer(admin(CAPITALE), new CommandeClient("c1", null,
                    List.of(LIRE), false))).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("refuse un scope inconnu, aucun scope, et un identifiant de client déjà pris sur la plateforme")
        void scopesEtUnicite() {
            alpha(false);

            assertThatThrownBy(() -> administrer.enregistrer(admin(CAPITALE), new CommandeClient("c1", "svc.alpha",
                    List.of("telesoin.tout"), false))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Scope inconnu");
            assertThatThrownBy(() -> administrer.enregistrer(admin(CAPITALE), new CommandeClient("c1", "svc.alpha",
                    List.of(), null))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("scope");
            assertThatThrownBy(() -> administrer.enregistrer(admin(CAPITALE), new CommandeClient("c1", "svc.alpha",
                    null, null))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> administrer.enregistrer(admin(ABITIBI), new CommandeClient("partenaire-alpha",
                    "svc.abitibi", List.of(LIRE), false))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà");
        }

        @Test
        @DisplayName("une révocation concurrente est un refus rédigé")
        void revocationConcurrente() {
            DepotClientsExternes concurrent = new ClientsExternesEnMemoire() {
                @Override
                public synchronized boolean revoquer(ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne r) {
                    return false;
                }
            };
            AdministrerLesClientsExternes gerer = new AdministrerLesClientsExternes(concurrent, comptes, HORLOGE,
                    UUID::randomUUID);
            VueClient enregistre = gerer.enregistrer(admin(CAPITALE), new CommandeClient("c2", "svc.alpha",
                    List.of(LIRE), false));

            assertThatThrownBy(() -> gerer.revoquer(admin(CAPITALE), enregistre.identifiant(), "fin"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("rechargez");
        }
    }

    @Nested
    @DisplayName("Authentification d'un jeton")
    class Authentification {

        @Test
        @DisplayName("admet le client : établissement et compte de l'enregistrement, scopes demandés et accordés")
        void admis() {
            alpha(false);

            ClientAuthentifie admis = authentifier.authentifier(jeton("partenaire-alpha", LIRE,
                    "telesoin.mandats.echanger"));

            assertThat(admis.client()).isEqualTo(new IdentifiantDeClient("partenaire-alpha"));
            assertThat(admis.etablissement()).isEqualTo(CAPITALE);
            assertThat(admis.identite()).isEqualTo("svc.alpha");
            assertThat(admis.roles()).containsExactly(Role.ROLE_TS_PARTENAIRE);
            assertThat(admis.nomAffichage()).isEqualTo("Service svc.alpha — client partenaire-alpha");
            assertThat(admis.scopes()).containsExactly(ScopeDEchange.DEMANDES_LIRE);
            assertThat(new JetonPresente("x", null, null, null).scopes()).isEmpty();
        }

        @Test
        @DisplayName("refuse un client inconnu, illisible, révoqué, ou dont le jeton n'est pas lié alors qu'il le doit")
        void refus() {
            VueClient enregistre = alpha(true);

            assertThatThrownBy(() -> authentifier.authentifier(jeton("inconnu", LIRE))).isInstanceOf(JetonRefuse.class)
                    .extracting("motif").isEqualTo(JetonRefuse.Motif.CLIENT_INCONNU);
            assertThatThrownBy(() -> authentifier.authentifier(jeton("a b", LIRE))).isInstanceOf(JetonRefuse.class)
                    .extracting("motif").isEqualTo(JetonRefuse.Motif.IDENTIFIANT_ILLISIBLE);
            assertThatThrownBy(() -> authentifier.authentifier(jeton(null, LIRE))).isInstanceOf(JetonRefuse.class);
            assertThatThrownBy(() -> authentifier.authentifier(jeton("partenaire-alpha", LIRE)))
                    .isInstanceOf(JetonRefuse.class).extracting("motif").isEqualTo(JetonRefuse.Motif.JETON_NON_LIE);
            assertThat(authentifier.authentifier(new JetonPresente("partenaire-alpha", List.of(LIRE),
                    Optional.of("empreinte"), Optional.of("empreinte"))).scopes()).hasSize(1);

            administrer.revoquer(admin(CAPITALE), enregistre.identifiant(), "fin");
            assertThatThrownBy(() -> authentifier.authentifier(new JetonPresente("partenaire-alpha", List.of(LIRE),
                    Optional.of("empreinte"), Optional.of("empreinte")))).isInstanceOf(JetonRefuse.class)
                    .extracting("motif").isEqualTo(JetonRefuse.Motif.CLIENT_REVOQUE);
        }

        @Test
        @DisplayName("refuse quand le compte de service est désactivé, disparu ou hors d'usage")
        void compteHorsDUsage() {
            alpha(false);
            horsDUsage.add("svc.alpha");
            assertThatThrownBy(() -> authentifier.authentifier(jeton("partenaire-alpha", LIRE)))
                    .isInstanceOf(JetonRefuse.class).extracting("motif").isEqualTo(JetonRefuse.Motif.COMPTE_HORS_D_USAGE);
            horsDUsage.clear();

            CompteUtilisateur desactive = compte("svc.alpha", CAPITALE, Role.ROLE_TS_PARTENAIRE);
            desactive.desactiver();
            comptes.avec(desactive);
            assertThatThrownBy(() -> authentifier.authentifier(jeton("partenaire-alpha", LIRE)))
                    .isInstanceOf(JetonRefuse.class);

            comptes.avec(compte("svc.alpha", ABITIBI, Role.ROLE_TS_PARTENAIRE));
            assertThatThrownBy(() -> authentifier.authentifier(jeton("partenaire-alpha", LIRE)))
                    .as("un compte homonyme d'un autre établissement n'est pas le compte de service")
                    .isInstanceOf(JetonRefuse.class);
        }
    }

    @Nested
    @DisplayName("Journal des appels")
    class Journal {

        @Test
        @DisplayName("chaque appel admis est consigné : client, méthode, adresse et statut; réussi sous 400 seulement")
        void consigner() {
            DepotsEnMemoire.Journal journal = new DepotsEnMemoire.Journal();
            List<EntreeJournal> entrees = journal.contenu;
            ConsignerLesAppelsExternes consigner = new ConsignerLesAppelsExternes(journal, HORLOGE);
            ContexteAutorisation service = new ContexteAutorisation("svc.alpha", CAPITALE, Set.of(),
                    Set.of(Role.ROLE_TS_PARTENAIRE));

            consigner.consigner(service, new AppelExterne("partenaire-alpha", "GET", "/api/externe/v1/portail", 200,
                    MIDI.minusMillis(40)));
            consigner.consigner(service, new AppelExterne("partenaire-alpha", "POST",
                    "/api/externe/v1/mandats/" + "m".repeat(300), 403, MIDI));

            assertThat(entrees).hasSize(2);
            EntreeJournal lu = entrees.getFirst();
            assertThat(lu.acte()).isEqualTo(ActeJournalise.APPELER_L_API_EXTERNE);
            assertThat(lu.auteur()).isEqualTo("svc.alpha");
            assertThat(lu.etablissement()).isEqualTo(CAPITALE);
            assertThat(lu.reussi()).isTrue();
            assertThat(lu.dureeMillisecondes()).isEqualTo(40);
            assertThat(lu.precision()).isEqualTo("client partenaire-alpha : GET /api/externe/v1/portail → 200");
            assertThat(entrees.get(1).reussi()).isFalse();
            assertThat(entrees.get(1).precision()).hasSize(EntreeJournal.PRECISION_MAXIMALE).endsWith("…");
        }
    }
}
