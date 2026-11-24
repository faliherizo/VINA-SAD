package ca.vinaitsolution.telesoin.application.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.domain.conservation.DossiersEnLectureSeule;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.AnnuaireDossierClinique;
import ca.vinaitsolution.telesoin.domain.usager.ChangementDeChamp;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.RapprochementUsager;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Trois voies d'entrée pour une seule fiche : saisie, dossier clinique, fichier.
 *
 * <p>Ce que ces cas fixent tient en une phrase : <strong>un import relancé ne doit pas doubler la
 * cohorte</strong>. C'est le défaut le plus coûteux de cette fonction, parce qu'il ne se voit pas —
 * l'import annonce « terminé », les fiches existent, et ce n'est qu'au moment d'analyser qu'on
 * découvre que les mesures d'une même personne se sont réparties entre deux dossiers.
 */
@DisplayName("Registre des usagers — cas d'utilisation")
class GererLesUsagersTest {

    private static final IdentifiantEtablissement SQ_CN = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MAINTENANT = Instant.parse("2026-08-18T12:00:00Z");
    private static final String NAM_LOUISE = "TREL48031212";
    private static final String NAM_ROBERT = "GAGR52110518";

    private UsagersEnMemoire depot;
    private AnnuaireSimule annuaire;
    private FicheUsagerEnMemoire.Historique historique;
    private GererLesUsagers cas;

    @BeforeEach
    void preparer() {
        depot = new UsagersEnMemoire();
        annuaire = new AnnuaireSimule();
        historique = new FicheUsagerEnMemoire.Historique();
        cas = new GererLesUsagers(depot, annuaire, Clock.fixed(MAINTENANT, ZoneOffset.UTC), historique);
    }

    @Nested
    @DisplayName("Dossiers archivés (ADR-0092)")
    class Archives {

        @Test
        @DisplayName("la liste courante écarte les dossiers archivés; le filtre « archivés » ne montre qu'eux")
        void filtre() {
            GererLesUsagers.VueUsager louise = cas.creer(inscription(), saisieLouise());
            GererLesUsagers.VueUsager robert = cas.creer(inscription(), new GererLesUsagers.Saisie(NAM_ROBERT,
                    "Gagnon", "Robert", LocalDate.of(1952, 11, 5), null, null));
            IdentifiantUsager archive = new IdentifiantUsager(java.util.UUID.fromString(robert.identifiant()));
            GererLesUsagers avecArchives = new GererLesUsagers(new GererLesUsagers.Registre(depot,
                    new DossiersEnLectureSeule() {
                        @Override
                        public boolean estArchive(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
                            return usager.equals(archive);
                        }

                        @Override
                        public Set<IdentifiantUsager> archives(IdentifiantEtablissement etablissement) {
                            return Set.of(archive);
                        }
                    }), annuaire, Clock.fixed(MAINTENANT, ZoneOffset.UTC), historique);
            ContexteAutorisation administration = new ContexteAutorisation("admin", SQ_CN, Set.of(),
                    Set.of(Role.ROLE_TS_ADMINISTRATION, Role.ROLE_TS_INSCRIPTION));

            assertThat(avecArchives.rechercher(administration, "", Pagination.premiere()).elements())
                    .extracting(GererLesUsagers.VueUsager::identifiant).containsExactly(louise.identifiant());
            assertThat(avecArchives.rechercherLesArchives(administration, "", Pagination.premiere()).elements())
                    .extracting(GererLesUsagers.VueUsager::identifiant).containsExactly(robert.identifiant());
            assertThat(cas.rechercher(administration, "", Pagination.premiere()).elements()).hasSize(2);
            assertThatThrownBy(() -> avecArchives.rechercherLesArchives(intervenante(), "", Pagination.premiere()))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    private ContexteAutorisation inscription() {
        return new ContexteAutorisation("agent.inscription", SQ_CN, Set.of(),
                Set.of(Role.ROLE_TS_INSCRIPTION));
    }

    private ContexteAutorisation intervenante() {
        return new ContexteAutorisation("inf.tremblay", SQ_CN, Set.of(),
                Set.of(Role.ROLE_TS_INTERVENANT));
    }

    private static GererLesUsagers.Saisie saisieLouise() {
        return new GererLesUsagers.Saisie(NAM_LOUISE, "Tremblay", "Louise",
                LocalDate.of(1948, 3, 12), "418-555-0148", null);
    }

    @Nested
    @DisplayName("Saisie")
    class Saisie {

        @Test
        @DisplayName("crée une fiche et lui donne un identifiant technique")
        void creation() {
            GererLesUsagers.VueUsager vue = cas.creer(inscription(), saisieLouise());

            assertThat(vue.identifiant()).isNotBlank();
            assertThat(vue.nomAffichage()).isEqualTo("Tremblay, Louise");
            assertThat(vue.namFormate()).isEqualTo("TREL-4803-1212");
            assertThat(vue.libelleSource()).isEqualTo(SourceUsager.SAISIE_MANUELLE.libelle());
        }

        @Test
        @DisplayName("une seconde saisie du même numéro met à jour, elle ne double pas")
        void pasDeDoublon() {
            GererLesUsagers.VueUsager premiere = cas.creer(inscription(), saisieLouise());

            GererLesUsagers.VueUsager seconde = cas.creer(inscription(),
                    new GererLesUsagers.Saisie(NAM_LOUISE, "Tremblay-Côté", "Louise",
                            LocalDate.of(1948, 3, 12), "418-555-0148", null));

            assertThat(depot.contenu).hasSize(1);
            assertThat(seconde.identifiant())
                    .as("le lien avec les mesures déjà reçues ne doit pas se rompre")
                    .isEqualTo(premiere.identifiant());
            assertThat(seconde.nom()).isEqualTo("Tremblay-Côté");
            assertThat(historique.modifications).as("critère 3.4 : le nom réécrit entre à l'historique")
                    .singleElement().satisfies(modification -> {
                        assertThat(modification.auteur()).isEqualTo("agent.inscription");
                        assertThat(modification.survenueA()).isEqualTo(MAINTENANT);
                        assertThat(modification.changements()).containsExactly(new ChangementDeChamp(
                                ChangementDeChamp.NOM, "Tremblay", "Tremblay-Côté"));
                    });
        }

        @Test
        @DisplayName("une saisie identique ne laisse aucune version vide à l'historique")
        void saisieIdentique() {
            cas.creer(inscription(), saisieLouise());
            cas.creer(inscription(), saisieLouise());

            assertThat(historique.modifications).isEmpty();
        }

        @Test
        @DisplayName("une intervenante ne crée pas de fiche")
        void habilitationExigee() {
            assertThatThrownBy(() -> cas.creer(intervenante(), saisieLouise()))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("mais elle recherche et consulte")
        void lectureOuverteALEquipe() {
            GererLesUsagers.VueUsager vue = cas.creer(inscription(), saisieLouise());

            assertThat(cas.rechercher(intervenante(), "trem", new Pagination(0, 25)).elements())
                    .hasSize(1);
            assertThat(cas.consulter(intervenante(),
                    IdentifiantUsager.de(vue.identifiant())).nom()).isEqualTo("Tremblay");
        }

        @Test
        @DisplayName("consulter une fiche absente est une ressource introuvable, non une erreur muette")
        void ficheAbsente() {
            assertThatThrownBy(() -> cas.consulter(intervenante(),
                    IdentifiantUsager.de("11111111-1111-4111-8111-111111111111")))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Dossier clinique")
    class DossierClinique {

        @Test
        @DisplayName("signale qui est déjà inscrit, pour éviter un second rapatriement")
        void dejaInscrit() {
            cas.creer(inscription(), saisieLouise());

            GererLesUsagers.VueAnnuaire annuaireVu =
                    cas.chercherAuDossierClinique(inscription(), "");

            assertThat(annuaireVu.source()).isNotBlank();
            assertThat(annuaireVu.identites())
                    .filteredOn(identite -> identite.nam().equals(NAM_LOUISE))
                    .singleElement()
                    .satisfies(identite -> assertThat(identite.dejaInscrit()).isTrue());
            assertThat(annuaireVu.identites())
                    .filteredOn(identite -> identite.nam().equals(NAM_ROBERT))
                    .singleElement()
                    .satisfies(identite -> assertThat(identite.dejaInscrit()).isFalse());
        }

        @Test
        @DisplayName("rapatrie une personne nouvelle sans arbitrage")
        void rapatriementDUneNouvelle() {
            GererLesUsagers.VueUsager vue = cas.rapatrier(inscription(), NAM_ROBERT, false);

            assertThat(vue.nomAffichage()).isEqualTo("Gagnon, Robert");
            assertThat(vue.libelleSource()).isEqualTo(SourceUsager.DOSSIER_CLINIQUE.libelle());
        }

        @Test
        @DisplayName("refuse d'écraser une fiche divergente sans confirmation")
        void divergenceSansConfirmation() {
            cas.creer(inscription(), new GererLesUsagers.Saisie(NAM_LOUISE, "Tremblay", "Louise",
                    LocalDate.of(1948, 3, 12), "418-555-0000", null));

            // L'équipe a pu corriger un téléphone que le dossier n'a pas encore : l'écraser sans
            // le montrer perdrait la correction sans trace.
            assertThatThrownBy(() -> cas.rapatrier(inscription(), NAM_LOUISE, false))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("écarts");
        }

        @Test
        @DisplayName("rapatrie après confirmation explicite")
        void divergenceConfirmee() {
            cas.creer(inscription(), new GererLesUsagers.Saisie(NAM_LOUISE, "Tremblay", "Louise",
                    LocalDate.of(1948, 3, 12), "418-555-0000", null));

            GererLesUsagers.VueUsager vue = cas.rapatrier(inscription(), NAM_LOUISE, true);

            assertThat(vue.telephone()).isEqualTo("418-555-0148");
            assertThat(depot.contenu).hasSize(1);
        }

        @Test
        @DisplayName("montre les écarts sans rien modifier")
        void comparaisonSansEffet() {
            cas.creer(inscription(), new GererLesUsagers.Saisie(NAM_LOUISE, "Tremblay", "Louise",
                    LocalDate.of(1948, 3, 12), "418-555-0000", null));

            RapprochementUsager rapprochement = cas.comparer(inscription(), NAM_LOUISE);

            assertThat(rapprochement.issue()).isEqualTo(RapprochementUsager.Issue.DIVERGENT);
            assertThat(depot.contenu.getFirst().telephone()).contains("418-555-0000");
        }

        @Test
        @DisplayName("une personne absente du dossier clinique n'est pas inventée")
        void absenteDuDossier() {
            assertThatThrownBy(() -> cas.rapatrier(inscription(), "BOUS73062012", false))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("le rapatriement est réservé à l'inscription")
        void habilitationExigee() {
            assertThatThrownBy(() -> cas.rapatrier(intervenante(), NAM_ROBERT, false))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> cas.chercherAuDossierClinique(intervenante(), ""))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Import de fichier")
    class ImportDeFichier {

        @Test
        @DisplayName("distingue ce qui est créé, ce qui existait, et ce qui est refusé")
        void compteRendu() {
            cas.creer(inscription(), saisieLouise());

            GererLesUsagers.CompteRenduImport compte = cas.importerUnFichier(inscription(), """
                    nam;nom;prenom;dateDeNaissance
                    %s;Tremblay;Louise;1948-03-12
                    %s;Gagnon;Robert;1952-11-05
                    PAS-UN-NAM;Boucher;Sophie;1973-06-20
                    """.formatted(NAM_LOUISE, NAM_ROBERT));

            // Un import qui annoncerait « terminé » sans dire ce qu'il a écarté ferait croire à une
            // cohorte complète.
            assertThat(compte.creees()).isEqualTo(1);
            assertThat(compte.deja()).isEqualTo(1);
            assertThat(compte.refusees()).isEqualTo(1);
            assertThat(compte.refus()).singleElement()
                    .satisfies(refus -> assertThat(refus.numeroLigne()).isEqualTo(4));
            assertThat(depot.contenu).hasSize(2);
        }

        @Test
        @DisplayName("un import relancé ne double pas la cohorte")
        void importIdempotent() {
            String fichier = """
                    nam;nom;prenom;dateDeNaissance
                    %s;Tremblay;Louise;1948-03-12
                    %s;Gagnon;Robert;1952-11-05
                    """.formatted(NAM_LOUISE, NAM_ROBERT);

            cas.importerUnFichier(inscription(), fichier);
            GererLesUsagers.CompteRenduImport second = cas.importerUnFichier(inscription(), fichier);

            assertThat(depot.contenu).hasSize(2);
            assertThat(second.creees()).isZero();
            assertThat(second.deja()).isEqualTo(2);
        }

        @Test
        @DisplayName("l'import est réservé à l'inscription")
        void habilitationExigee() {
            assertThatThrownBy(() -> cas.importerUnFichier(intervenante(), "nam;nom\nx;y"))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    /** Annuaire simulé : deux personnes, dont l'une porte un téléphone que le local peut ignorer. */
    private static final class AnnuaireSimule implements AnnuaireDossierClinique {

        private final List<Usager.Identite> identites = List.of(
                new Usager.Identite(new NumeroAssuranceMaladie(NAM_LOUISE), "Tremblay", "Louise",
                        LocalDate.of(1948, 3, 12), "418-555-0148", null),
                new Usager.Identite(new NumeroAssuranceMaladie(NAM_ROBERT), "Gagnon", "Robert",
                        LocalDate.of(1952, 11, 5), "418-555-0152", null));

        @Override
        public List<Usager.Identite> rechercher(String terme) {
            if (terme == null || terme.isBlank()) {
                return identites;
            }
            String aiguille = terme.toLowerCase();
            return identites.stream()
                    .filter(identite -> identite.nom().toLowerCase().contains(aiguille)
                            || identite.nam().valeur().toLowerCase().contains(aiguille))
                    .toList();
        }

        @Override
        public Optional<Usager.Identite> parNam(NumeroAssuranceMaladie nam) {
            return identites.stream().filter(identite -> identite.nam().equals(nam)).findFirst();
        }

        @Override
        public String libelleSource() {
            return "Annuaire simulé";
        }
    }

    /** Registre en mémoire, cloisonné par établissement comme l'adaptateur réel. */
    private static final class UsagersEnMemoire implements DepotUsagers {

        private final List<Usager> contenu = new ArrayList<>();

        @Override
        public void enregistrer(Usager usager) {
            contenu.removeIf(existant -> existant.identifiant().equals(usager.identifiant()));
            contenu.add(usager);
        }

        @Override
        public Optional<Usager> parIdentifiant(ContexteAutorisation contexte,
                                               IdentifiantUsager identifiant) {
            return contenu.stream()
                    .filter(usager -> usager.identifiant().equals(identifiant))
                    .filter(usager -> usager.etablissement().equals(contexte.etablissement()))
                    .findFirst();
        }

        @Override
        public Optional<Usager> parNam(ContexteAutorisation contexte, NumeroAssuranceMaladie nam) {
            return contenu.stream()
                    .filter(usager -> usager.nam().equals(nam))
                    .filter(usager -> usager.etablissement().equals(contexte.etablissement()))
                    .findFirst();
        }

        @Override
        public List<Usager> parIdentifiants(ContexteAutorisation contexte,
                                            java.util.Collection<IdentifiantUsager> identifiants) {
            return contenu.stream()
                    .filter(usager -> usager.etablissement().equals(contexte.etablissement()))
                    .filter(usager -> identifiants.contains(usager.identifiant()))
                    .toList();
        }

        @Override
        public Page<Usager> rechercher(ContexteAutorisation contexte, String terme,
                                       Pagination pagination) {
            String aiguille = terme == null ? "" : terme.toLowerCase();
            List<Usager> retenus = contenu.stream()
                    .filter(usager -> usager.etablissement().equals(contexte.etablissement()))
                    .filter(usager -> usager.nom().toLowerCase().contains(aiguille)
                            || usager.prenom().toLowerCase().contains(aiguille)
                            || usager.nam().valeur().toLowerCase().contains(aiguille))
                    .toList();
            return Page.de(retenus, pagination, retenus.size());
        }

        @Override
        public Page<Usager> rechercher(ContexteAutorisation contexte, String terme, Pagination pagination,
                                       Restriction restriction) {
            List<Usager> retenus = rechercher(contexte, terme, new Pagination(0, Pagination.TAILLE_MAXIMALE)).elements().stream()
                    .filter(usager -> restriction.retient(usager.identifiant())).toList();
            return Page.de(retenus, pagination, retenus.size());
        }
    }
}
