package ca.vinaitsolution.telesoin.domain.conservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Devis 16.19, 16.14 (ADR-0036) — durées, catégories, règles versionnées et gels. */
@DisplayName("Calendrier de conservation et gels (ADR-0036)")
class CalendrierEtGelsTest {

    static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    static final Instant MAINTENANT = Instant.parse("2026-11-19T15:00:00Z");
    static final IdentifiantValeur DOSSIER = new IdentifiantValeur(UUID.randomUUID());
    static final IdentifiantValeur JOURNAL = new IdentifiantValeur(UUID.randomUUID());
    static final IdentifiantValeur DOCUMENTS = new IdentifiantValeur(UUID.randomUUID());

    static CategorieDeConservation dossier() {
        return new CategorieDeConservation(DOSSIER, "Dossier de l'usager", true,
                Optional.of(ObjetConserve.DOSSIER_DE_L_USAGER));
    }

    static CategorieDeConservation journal() {
        return new CategorieDeConservation(JOURNAL, "Journal d'utilisation", true,
                Optional.of(ObjetConserve.JOURNAL_D_UTILISATION));
    }

    static Consignation consignation(String par) {
        return new Consignation(UUID.randomUUID(), ICI, par, MAINTENANT);
    }

    static TermesDeLaRegle termes(DureeDeConservation duree, PointDeDepart depart, LocalDate enVigueur) {
        return new TermesDeLaRegle(duree, depart, enVigueur, "Calendrier approuvé, règle 100-12");
    }

    @Nested
    @DisplayName("Durée")
    class Duree {

        @Test
        @DisplayName("en mois, elle fait échoir; à fixer ou permanente, elle ne détruit rien")
        void echeances() {
            LocalDate depart = LocalDate.of(2020, 1, 31);
            assertThat(DureeDeConservation.enMois(24).echeance(depart)).contains(LocalDate.of(2022, 1, 31));
            assertThat(DureeDeConservation.aFixer().echeance(depart)).isEmpty();
            assertThat(DureeDeConservation.conservationPermanente().echeance(depart)).isEmpty();
            assertThat(DureeDeConservation.enMois(24).enClair()).isEqualTo("24 mois");
            assertThat(DureeDeConservation.aFixer().enClair()).isEqualTo("À fixer par l'établissement");
            assertThat(DureeDeConservation.conservationPermanente().enClair()).isEqualTo("Conservation permanente");
            assertThat(DureeDeConservation.aFixer().estEnMois()).isFalse();
        }

        @Test
        @DisplayName("de 1 à 1200 mois, jamais à la fois en mois et permanente")
        void bornes() {
            assertThatThrownBy(() -> DureeDeConservation.enMois(0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> DureeDeConservation.enMois(1201)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DureeDeConservation(12, true)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("permanente");
            assertThat(DureeDeConservation.enMois(1).mois()).isOne();
            assertThat(DureeDeConservation.enMois(1200).mois()).isEqualTo(1200);
        }
    }

    @Nested
    @DisplayName("Catégorie lue du référentiel")
    class Categorie {

        private ValeurDeReferentiel valeur(Map<String, String> attributs, boolean active) {
            return new ValeurDeReferentiel(DOSSIER, ICI, CategorieDeConservation.REFERENTIEL, "DOSSIER_USAGER",
                    new Libelles("Dossier de l'usager", "Patient record"), 0, active, null, new TreeMap<>(attributs), null);
        }

        @Test
        @DisplayName("l'attribut objetConserve dit ce que la catégorie épure; « AUCUN » ou absent : rien")
        void objet() {
            CategorieDeConservation lue = CategorieDeConservation.depuis(valeur(
                    Map.of(CategorieDeConservation.ATTRIBUT_OBJET, "DOSSIER_DE_L_USAGER"), true));
            assertThat(lue.objet()).contains(ObjetConserve.DOSSIER_DE_L_USAGER);
            assertThat(lue.libelle()).isEqualTo("Dossier de l'usager");
            assertThat(lue.gouverne(ObjetConserve.DOSSIER_DE_L_USAGER)).isTrue();
            assertThat(lue.gouverne(ObjetConserve.JOURNAL_D_UTILISATION)).isFalse();
            assertThat(CategorieDeConservation.depuis(valeur(Map.of(CategorieDeConservation.ATTRIBUT_OBJET,
                    CategorieDeConservation.AUCUN_OBJET), true)).objet()).isEmpty();
            assertThat(CategorieDeConservation.depuis(valeur(Map.of(), true)).objet()).isEmpty();
        }

        @Test
        @DisplayName("une catégorie retirée ne gouverne plus rien")
        void retiree() {
            CategorieDeConservation retiree = CategorieDeConservation.depuis(valeur(
                    Map.of(CategorieDeConservation.ATTRIBUT_OBJET, "DOSSIER_DE_L_USAGER"), false));
            assertThat(retiree.gouverne(ObjetConserve.DOSSIER_DE_L_USAGER)).isFalse();
        }

        @Test
        @DisplayName("les choix de l'attribut : le défaut, puis chaque objet que le code sait épurer")
        void choix() {
            assertThat(CategorieDeConservation.choixDObjet())
                    .containsExactly("AUCUN", "DOSSIER_DE_L_USAGER", "JOURNAL_D_UTILISATION", "PIECES_JOINTES");
            assertThat(ObjetConserve.DOSSIER_DE_L_USAGER.libelle()).isEqualTo("Dossier de l'usager");
            assertThat(ObjetConserve.JOURNAL_D_UTILISATION.pointsDeDepartAdmis())
                    .containsExactly(PointDeDepart.DATE_DE_L_ENTREE);
            assertThat(PointDeDepart.FIN_DU_DERNIER_EPISODE.libelle()).isEqualTo("Fin du dernier épisode de suivi");
        }
    }

    @Nested
    @DisplayName("Règles versionnées")
    class Regles {

        @Test
        @DisplayName("CE-11 : versions numérotées, la plus récente déjà en vigueur s'applique; aucune avant la précédente")
        void versions() {
            CalendrierDeConservation vide = new CalendrierDeConservation(List.of());
            RegleDeConservation premiere = vide.consigner(dossier(), termes(DureeDeConservation.enMois(24),
                    PointDeDepart.INSCRIPTION, LocalDate.of(2026, 6, 1)), consignation("admin.a"));
            CalendrierDeConservation un = new CalendrierDeConservation(List.of(premiere));
            RegleDeConservation seconde = un.consigner(dossier(), termes(DureeDeConservation.enMois(60),
                    PointDeDepart.DERNIERE_ACTIVITE, LocalDate.of(2027, 1, 1)), consignation("admin.a"));
            CalendrierDeConservation deux = new CalendrierDeConservation(List.of(premiere, seconde));

            assertThat(premiere.version()).isOne();
            assertThat(seconde.version()).isEqualTo(2);
            assertThat(deux.versions(DOSSIER)).extracting(RegleDeConservation::version).containsExactly(2, 1);
            assertThat(deux.enVigueur(DOSSIER, LocalDate.of(2026, 5, 31))).isEmpty();
            assertThat(deux.enVigueur(DOSSIER, LocalDate.of(2026, 12, 31))).contains(premiere);
            assertThat(deux.enVigueur(DOSSIER, LocalDate.of(2027, 1, 1))).contains(seconde);
            assertThat(deux.versions(JOURNAL)).isEmpty();
            assertThatThrownBy(() -> deux.consigner(dossier(), termes(DureeDeConservation.enMois(12),
                    PointDeDepart.INSCRIPTION, LocalDate.of(2026, 12, 31)), consignation("admin.a")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("version 2");
        }

        @Test
        @DisplayName("CE-08 : le journal se conserve au moins 12 mois; 12 mois, à fixer et permanente sont admis")
        void journalDouzeMois() {
            CalendrierDeConservation vide = new CalendrierDeConservation(List.of());
            LocalDate jour = LocalDate.of(2026, 11, 19);
            assertThatThrownBy(() -> vide.consigner(journal(), termes(DureeDeConservation.enMois(6),
                    PointDeDepart.DATE_DE_L_ENTREE, jour), consignation("a")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("12 mois");
            assertThat(vide.consigner(journal(), termes(DureeDeConservation.enMois(12), PointDeDepart.DATE_DE_L_ENTREE,
                    jour), consignation("a")).termes().duree().mois()).isEqualTo(12);
            assertThat(vide.consigner(journal(), termes(DureeDeConservation.aFixer(), PointDeDepart.DATE_DE_L_ENTREE,
                    jour), consignation("a")).enClair()).isEqualTo("À fixer par l'établissement");
            assertThat(vide.consigner(dossier(), termes(DureeDeConservation.enMois(6), PointDeDepart.INSCRIPTION,
                    jour), consignation("a")).enClair()).isEqualTo("6 mois après « Inscription de l'usager »");
        }

        @Test
        @DisplayName("le point de départ se date pour l'objet; une catégorie sans objet admet tout; une retirée rien")
        void compatibilite() {
            CalendrierDeConservation vide = new CalendrierDeConservation(List.of());
            LocalDate jour = LocalDate.of(2026, 11, 19);
            assertThatThrownBy(() -> vide.consigner(dossier(), termes(DureeDeConservation.enMois(24),
                    PointDeDepart.DATE_DE_L_ENTREE, jour), consignation("a")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne se date pas");
            CategorieDeConservation documents = new CategorieDeConservation(DOCUMENTS, "Documents numérisés", true,
                    Optional.empty());
            assertThat(vide.consigner(documents, termes(DureeDeConservation.enMois(3), PointDeDepart.DATE_DE_L_ENTREE,
                    jour), consignation("a")).categorie()).isEqualTo(DOCUMENTS);
            CategorieDeConservation retiree = new CategorieDeConservation(DOCUMENTS, "Documents", false, Optional.empty());
            assertThatThrownBy(() -> vide.consigner(retiree, termes(DureeDeConservation.enMois(3),
                    PointDeDepart.INSCRIPTION, jour), consignation("a")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("retirée");
        }

        @Test
        @DisplayName("les termes exigent durée, point de départ, date et une référence d'approbation d'au plus 300 caractères")
        void termesValides() {
            LocalDate jour = LocalDate.of(2026, 11, 19);
            DureeDeConservation duree = DureeDeConservation.enMois(1);
            assertThatThrownBy(() -> new TermesDeLaRegle(null, PointDeDepart.INSCRIPTION, jour, "r"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TermesDeLaRegle(duree, null, jour, "r")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TermesDeLaRegle(duree, PointDeDepart.INSCRIPTION, null, "r"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TermesDeLaRegle(duree, PointDeDepart.INSCRIPTION, jour, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("référence");
            assertThatThrownBy(() -> new TermesDeLaRegle(duree, PointDeDepart.INSCRIPTION, jour, "  "))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new TermesDeLaRegle(duree, PointDeDepart.INSCRIPTION, jour, "x".repeat(301)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("300");
            assertThat(new TermesDeLaRegle(duree, PointDeDepart.INSCRIPTION, jour, "  R-1  ").referenceDApprobation())
                    .isEqualTo("R-1");
        }

        @Test
        @DisplayName("une règle porte sa consignation, sa catégorie, ses termes, et une version d'au moins 1")
        void regleValide() {
            TermesDeLaRegle termes = termes(DureeDeConservation.enMois(1), PointDeDepart.INSCRIPTION,
                    LocalDate.of(2026, 1, 1));
            assertThatThrownBy(() -> new RegleDeConservation(null, DOSSIER, 1, termes)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleDeConservation(consignation("a"), null, 1, termes))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleDeConservation(consignation("a"), DOSSIER, 1, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleDeConservation(consignation("a"), DOSSIER, 0, termes))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("1");
        }
    }

    @Nested
    @DisplayName("Gels")
    class Gels {

        private final ActeDeGel pose = new ActeDeGel("Recours en responsabilité", "Contentieux, dossier 2026-44",
                "admin.a", MAINTENANT);

        @Test
        @DisplayName("un gel d'usager suspend cet usager, et lui seul, jusqu'à sa levée")
        void usager() {
            UUID usager = UUID.randomUUID();
            GelDeConservation gel = GelDeConservation.surLUsager(UUID.randomUUID(), ICI, usager, pose);

            assertThat(gel.estActif()).isTrue();
            assertThat(gel.suspendLUsager(usager)).isTrue();
            assertThat(gel.suspendLUsager(UUID.randomUUID())).isFalse();
            assertThat(gel.suspendLaCategorie(DOSSIER)).isFalse();

            GelDeConservation leve = gel.lever(new ActeDeGel("Recours réglé", "Contentieux", "admin.b",
                    MAINTENANT.plusSeconds(60)));
            assertThat(leve.estActif()).isFalse();
            assertThat(leve.suspendLUsager(usager)).isFalse();
            assertThat(leve.levee()).isPresent();
        }

        @Test
        @DisplayName("un gel de catégorie suspend la catégorie; il se lève une fois, jamais avant sa pose")
        void categorie() {
            GelDeConservation gel = GelDeConservation.surLaCategorie(UUID.randomUUID(), ICI, DOSSIER, pose);
            assertThat(gel.suspendLaCategorie(DOSSIER)).isTrue();
            assertThat(gel.suspendLaCategorie(JOURNAL)).isFalse();
            assertThat(gel.suspendLUsager(UUID.randomUUID())).isFalse();
            assertThatThrownBy(() -> gel.lever(new ActeDeGel("m", "a", "p", MAINTENANT.minusSeconds(1))))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("avant");
            GelDeConservation leve = gel.lever(new ActeDeGel("m", "a", "p", MAINTENANT));
            assertThat(leve.suspendLaCategorie(DOSSIER)).isFalse();
            assertThatThrownBy(() -> leve.lever(new ActeDeGel("m", "a", "p", MAINTENANT)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà levé");
        }

        @Test
        @DisplayName("un gel vise un usager ou une catégorie, exactement l'un des deux")
        void cible() {
            UUID id = UUID.randomUUID();
            assertThatThrownBy(() -> new GelDeConservation(id, ICI, Optional.empty(), Optional.empty(), pose,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("soit");
            assertThatThrownBy(() -> new GelDeConservation(id, ICI, Optional.of(UUID.randomUUID()), Optional.of(DOSSIER),
                    pose, Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new GelDeConservation(null, ICI, Optional.empty(), Optional.of(DOSSIER), pose,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new GelDeConservation(id, null, Optional.empty(), Optional.of(DOSSIER), pose,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new GelDeConservation(id, ICI, null, Optional.of(DOSSIER), pose, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new GelDeConservation(id, ICI, Optional.empty(), null, pose, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new GelDeConservation(id, ICI, Optional.empty(), Optional.of(DOSSIER), null,
                    Optional.empty())).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new GelDeConservation(id, ICI, Optional.empty(), Optional.of(DOSSIER), pose, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("CE-10 (acte) : motif et autorité exigés, bornés, nettoyés; personne et instant exigés")
        void acte() {
            assertThatThrownBy(() -> new ActeDeGel(null, "a", "p", MAINTENANT)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("motif");
            assertThatThrownBy(() -> new ActeDeGel("m", " ", "p", MAINTENANT)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("autorité");
            assertThatThrownBy(() -> new ActeDeGel("x".repeat(1001), "a", "p", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("1000");
            assertThatThrownBy(() -> new ActeDeGel("m", "a", null, MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActeDeGel("m", "a", " ", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ActeDeGel("m", "a", "p", null)).isInstanceOf(RegleMetierViolee.class);
            ActeDeGel acte = new ActeDeGel("  motif ", " autorité ", "p", MAINTENANT);
            assertThat(acte.motif()).isEqualTo("motif");
            assertThat(acte.autorite()).isEqualTo("autorité");
        }
    }

    @Nested
    @DisplayName("Faits de l'usager")
    class Faits {

        @Test
        @DisplayName("chaque point de départ se date au fuseau de l'établissement; la date de l'entrée n'en est pas un")
        void depart() {
            ZoneId toronto = ZoneId.of("America/Toronto");
            Instant tard = Instant.parse("2024-03-01T03:00:00Z");
            FaitsDeLUsager faits = new FaitsDeLUsager(UUID.randomUUID(), tard, tard.plusSeconds(86400 * 10),
                    Optional.of(tard.plusSeconds(86400 * 5)));
            assertThat(faits.depart(PointDeDepart.INSCRIPTION, toronto)).contains(LocalDate.of(2024, 2, 29));
            assertThat(faits.depart(PointDeDepart.DERNIERE_ACTIVITE, toronto)).contains(LocalDate.of(2024, 3, 10));
            assertThat(faits.depart(PointDeDepart.FIN_DU_DERNIER_EPISODE, toronto)).contains(LocalDate.of(2024, 3, 5));
            assertThat(faits.depart(PointDeDepart.DATE_DE_L_ENTREE, toronto)).isEmpty();
        }

        @Test
        @DisplayName("les faits portent l'usager et ses dates")
        void valides() {
            UUID usager = UUID.randomUUID();
            assertThatThrownBy(() -> new FaitsDeLUsager(null, MAINTENANT, MAINTENANT, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FaitsDeLUsager(usager, null, MAINTENANT, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FaitsDeLUsager(usager, MAINTENANT, null, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FaitsDeLUsager(usager, MAINTENANT, MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }
}
