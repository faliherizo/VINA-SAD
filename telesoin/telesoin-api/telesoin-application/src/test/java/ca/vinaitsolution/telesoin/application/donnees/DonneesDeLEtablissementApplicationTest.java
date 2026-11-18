package ca.vinaitsolution.telesoin.application.donnees;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.donnees.ContenuDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.DemandeDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDemandesDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.DepotPaquetsDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.FichierDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.PaquetDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.ProducteurDePaquet;
import ca.vinaitsolution.telesoin.domain.donnees.SituationDeLaDemande;
import ca.vinaitsolution.telesoin.domain.donnees.TermesDeLaDemande;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * FONC-S03 / FONC-S04 — l'administration exporte toutes les données de son établissement, consigne
 * les demandes de l'organisme, et la remise s'inscrit d'elle-même quand le paquet y répond.
 */
@DisplayName("Export des données et demandes de transmission (FONC-S03, FONC-S04)")
class DonneesDeLEtablissementApplicationTest {

    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-11-17T15:00:00Z"),
            ZoneId.of("America/Toronto"));
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Empreinte EMPREINTE = new Empreinte("b".repeat(64));

    private final AtomicInteger compteur = new AtomicInteger();
    private final Horodatage horodatage = new Horodatage(HORLOGE,
            () -> UUID.fromString("00000000-0000-4000-8000-%012d".formatted(compteur.incrementAndGet())),
            DonneesDeLEtablissementApplicationTest::horlogeDe);
    private final PaquetsEnMemoire paquets = new PaquetsEnMemoire();
    private final DemandesEnMemoire demandes = new DemandesEnMemoire();
    private final ProducteurDEssai producteur = new ProducteurDEssai();
    private final ExporterLesDonnees exporter = new ExporterLesDonnees(producteur, paquets, demandes, horodatage);
    private final GererLesDemandesDeTransmission registre = new GererLesDemandesDeTransmission(demandes, horodatage);

    /** L'Abitibi est à l'heure de Kiritimati (DYN-05) : au même instant, un jour d'avance sur Toronto. */
    private static Clock horlogeDe(IdentifiantEtablissement etablissement) {
        return etablissement.equals(ABITIBI) ? HORLOGE.withZone(ZoneId.of("Pacific/Kiritimati")) : HORLOGE;
    }

    private static ContexteAutorisation administration(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("admin." + etablissement.code(), etablissement, Set.of(),
                Set.of(Role.ROLE_TS_ADMINISTRATION));
    }

    private static ContexteAutorisation intervenant() {
        return new ContexteAutorisation("inf.tremblay", CAPITALE, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT));
    }

    private static TermesDeLaDemande termes() {
        return new TermesDeLaDemande("Dossiers des usagers 2026", LocalDate.of(2026, 11, 10),
                LocalDate.of(2026, 11, 24));
    }

    @Nested
    @DisplayName("Export")
    class Export {

        @Test
        @DisplayName("écrit le paquet de l'établissement du contexte vers la destination et en garde la preuve")
        void exporte() {
            ByteArrayOutputStream destination = new ByteArrayOutputStream();

            VuePaquet vue = exporter.executer(administration(CAPITALE), Optional.empty(), destination);

            assertThat(destination.toString(StandardCharsets.UTF_8)).isEqualTo("paquet de SQ-CN");
            assertThat(producteur.entetes).singleElement().satisfies(entete -> {
                assertThat(entete.etablissement()).isEqualTo(CAPITALE);
                assertThat(entete.produitPar()).isEqualTo("admin.SQ-CN");
                assertThat(entete.produitA()).isEqualTo(HORLOGE.instant());
            });
            assertThat(vue.identifiant()).isEqualTo(producteur.entetes.get(0).identifiant());
            assertThat(vue.lignes()).isEqualTo(7);
            assertThat(vue.empreinte()).isEqualTo(EMPREINTE.valeur());
            assertThat(vue.versionDuSchema()).isEqualTo("045-donnees-de-l-etablissement");
            assertThat(vue.demande()).isNull();
            assertThat(vue.fichiers()).extracting(VuePaquet.VueFichier::nom)
                    .containsExactly("donnees/usager.csv", "manifeste.json");
            assertThat(exporter.lister(administration(CAPITALE))).containsExactly(vue);
            assertThat(exporter.lister(administration(ABITIBI))).isEmpty();
        }

        @Test
        @DisplayName("en réponse à une demande : la remise s'inscrit, avec la date et l'empreinte du paquet")
        void remiseInscrite() {
            VueDemande demande = registre.consigner(administration(CAPITALE), termes());

            exporter.verifier(administration(CAPITALE), Optional.of(demande.identifiant()));
            VuePaquet paquet = exporter.executer(administration(CAPITALE), Optional.of(demande.identifiant()),
                    new ByteArrayOutputStream());

            assertThat(paquet.demande()).isEqualTo(demande.identifiant());
            VueDemande remise = registre.lister(administration(CAPITALE)).get(0);
            assertThat(remise.situation()).isEqualTo(SituationDeLaDemande.REMISE_DANS_LE_DELAI);
            assertThat(remise.remise()).isEqualTo(
                    new VueDemande.VueRemise(paquet.identifiant(), HORLOGE.instant(), EMPREINTE.valeur()));
        }

        @Test
        @DisplayName("une demande déjà remise n'en reçoit pas une seconde, et rien n'est écrit")
        void dejaRemise() {
            VueDemande demande = registre.consigner(administration(CAPITALE), termes());
            Optional<UUID> visee = Optional.of(demande.identifiant());
            exporter.executer(administration(CAPITALE), visee, new ByteArrayOutputStream());

            assertThatThrownBy(() -> exporter.verifier(administration(CAPITALE), visee))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> exporter.executer(administration(CAPITALE), visee, new ByteArrayOutputStream()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(producteur.entetes).hasSize(1);
        }

        @Test
        @DisplayName("la demande d'un autre établissement est introuvable, et rien n'est écrit")
        void demandeDUnAutreEtablissement() {
            VueDemande chezAbitibi = registre.consigner(administration(ABITIBI), termes());
            Optional<UUID> visee = Optional.of(chezAbitibi.identifiant());

            assertThatThrownBy(() -> exporter.verifier(administration(CAPITALE), visee))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> exporter.executer(administration(CAPITALE), visee, new ByteArrayOutputStream()))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThat(producteur.entetes).isEmpty();
        }

        @Test
        @DisplayName("sans la permission, ni vérification, ni export, ni liste — et rien n'est écrit")
        void sansPermission() {
            Optional<UUID> aucune = Optional.empty();
            assertThatThrownBy(() -> exporter.verifier(intervenant(), aucune)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> exporter.executer(intervenant(), aucune, new ByteArrayOutputStream()))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> exporter.lister(intervenant())).isInstanceOf(AccesRefuse.class);
            assertThat(producteur.entetes).isEmpty();
        }

        @Test
        @DisplayName("les permissions résolues décident : le rôle codé seul ne suffit plus")
        void permissionsResolues() {
            ContexteAutorisation sansLaPermission = administration(CAPITALE).avecPermissions(Set.of());
            ContexteAutorisation avecLaPermission = intervenant()
                    .avecPermissions(Set.of("plateforme.donnees.exporter"));

            assertThatThrownBy(() -> exporter.lister(sansLaPermission)).isInstanceOf(AccesRefuse.class);
            assertThat(exporter.lister(avecLaPermission)).isEmpty();
        }
    }

    @Nested
    @DisplayName("Registre des demandes")
    class Registre {

        @Test
        @DisplayName("consigne la demande de l'organisme, avec son délai et le temps restant")
        void consigne() {
            VueDemande demande = registre.consigner(administration(CAPITALE), termes());

            assertThat(demande.objet()).isEqualTo("Dossiers des usagers 2026");
            assertThat(demande.recueLe()).isEqualTo(LocalDate.of(2026, 11, 10));
            assertThat(demande.echeance()).isEqualTo(LocalDate.of(2026, 11, 24));
            assertThat(demande.consigneePar()).isEqualTo("admin.SQ-CN");
            assertThat(demande.consigneeA()).isEqualTo(HORLOGE.instant());
            assertThat(demande.situation()).isEqualTo(SituationDeLaDemande.EN_COURS);
            assertThat(demande.joursRestants()).isEqualTo(7);
            assertThat(demande.remise()).isNull();
            assertThat(registre.lister(administration(CAPITALE))).containsExactly(demande);
            assertThat(registre.lister(administration(ABITIBI))).isEmpty();
        }

        @Test
        @DisplayName("DYN-05 : le délai de l'organisme se compte au jour civil de l'établissement")
        void delaiAuJourDeLEtablissement() {
            // 2026-11-17 15:00 UTC : déjà le 18 à Kiritimati; une demande reçue le 18 n'y est pas future.
            TermesDeLaDemande recueLe18 = new TermesDeLaDemande("Dossiers", LocalDate.of(2026, 11, 18),
                    LocalDate.of(2026, 11, 24));
            assertThatThrownBy(() -> registre.consigner(administration(CAPITALE), recueLe18))
                    .isInstanceOf(RegleMetierViolee.class);

            VueDemande aKiritimati = registre.consigner(administration(ABITIBI), recueLe18);

            assertThat(aKiritimati.joursRestants()).isEqualTo(6);
            assertThat(registre.lister(administration(ABITIBI))).singleElement()
                    .extracting(VueDemande::joursRestants).isEqualTo(6L);
        }

        @Test
        @DisplayName("sans la permission, ni consignation ni consultation")
        void sansPermission() {
            TermesDeLaDemande termes = termes();
            assertThatThrownBy(() -> registre.consigner(intervenant(), termes)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> registre.lister(intervenant())).isInstanceOf(AccesRefuse.class);
            assertThat(demandes.lignes).isEmpty();
        }
    }

    /** Écrit un contenu reconnaissable et rend un contenu de sept lignes. */
    private static final class ProducteurDEssai implements ProducteurDePaquet {

        private final List<EnTeteDuPaquet> entetes = new ArrayList<>();

        @Override
        public ContenuDuPaquet produire(EnTeteDuPaquet entete, OutputStream destination) {
            entetes.add(entete);
            try {
                destination.write(("paquet de " + entete.etablissement().code()).getBytes(StandardCharsets.UTF_8));
            } catch (java.io.IOException echec) {
                throw new java.io.UncheckedIOException(echec);
            }
            return new ContenuDuPaquet("045-donnees-de-l-etablissement",
                    List.of(new FichierDuPaquet("donnees/usager.csv", 7, 300, EMPREINTE),
                            new FichierDuPaquet("manifeste.json", 0, 900, EMPREINTE)),
                    EMPREINTE, 2048);
        }
    }

    private static final class PaquetsEnMemoire implements DepotPaquetsDeDonnees {

        private final List<PaquetDeDonnees> lignes = new ArrayList<>();

        @Override
        public void enregistrer(PaquetDeDonnees paquet) {
            lignes.add(paquet);
        }

        @Override
        public List<PaquetDeDonnees> lister(IdentifiantEtablissement etablissement) {
            return lignes.stream().filter(paquet -> paquet.entete().etablissement().equals(etablissement))
                    .sorted(Comparator.comparing((PaquetDeDonnees paquet) -> paquet.entete().produitA()).reversed())
                    .toList();
        }
    }

    private static final class DemandesEnMemoire implements DepotDemandesDeTransmission {

        private final Map<UUID, DemandeDeTransmission> lignes = new LinkedHashMap<>();

        @Override
        public void enregistrer(DemandeDeTransmission demande) {
            lignes.put(demande.consignation().identifiant(), demande);
        }

        @Override
        public Optional<DemandeDeTransmission> trouver(IdentifiantEtablissement etablissement, UUID identifiant) {
            return Optional.ofNullable(lignes.get(identifiant))
                    .filter(demande -> demande.consignation().etablissement().equals(etablissement));
        }

        @Override
        public List<DemandeDeTransmission> lister(IdentifiantEtablissement etablissement) {
            return lignes.values().stream()
                    .filter(demande -> demande.consignation().etablissement().equals(etablissement))
                    .toList();
        }
    }
}
