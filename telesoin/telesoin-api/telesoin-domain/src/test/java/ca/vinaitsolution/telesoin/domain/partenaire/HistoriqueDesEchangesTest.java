package ca.vinaitsolution.telesoin.domain.partenaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Addenda 2, Q21 (US-599, critères 8.2 et 8.4) : l'historique des échanges avec les partenaires sur une demande — une
 * chronologie unique, dans les deux sens, lue telle quelle par l'établissement et bornée au portail.
 */
@DisplayName("Historique des échanges avec les partenaires, par demande (addenda 2, Q21)")
class HistoriqueDesEchangesTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("ESSAI");
    private static final UUID EESAD = new UUID(4, 1);
    private static final UUID AUTRE = new UUID(4, 2);
    private static final IdentifiantEquipe SAD = new IdentifiantEquipe(new UUID(2, 1));
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(new UUID(3, 1));
    private static final Instant CONFIE = Instant.parse("2027-02-01T14:00:00Z");
    private static final UUID PIECE = new UUID(6, 1);
    private static final byte[] PDF = "%PDF-1.7 rapport".getBytes(StandardCharsets.UTF_8);

    private static Instant a(int minutes) {
        return CONFIE.plus(Duration.ofMinutes(minutes));
    }

    private static Mandat mandat(UUID identifiant, UUID partenaire) {
        return new Mandat(identifiant, ICI, partenaire, new UUID(5, 1), new UUID(7, 1), new UUID(8, 1), LOUISE, SAD,
                new IdentifiantValeur(new UUID(1, 1)), "eesad.julie", CONFIE, null);
    }

    private static EchangeAvecUnPartenaire proposee(int minutes, UUID partenaire) {
        return new EchangeAvecUnPartenaire(a(minutes), NatureDEchange.ORIENTATION_PROPOSEE, "inf.gagnon",
                CoteDeLEchange.ETABLISSEMENT, partenaire, SAD, Optional.empty(), Optional.of("Aide au bain"));
    }

    private static ReglesDuTypeDePartenaire regles(Set<FonctionDuPortail> fonctions, Optional<Integer> duree) {
        return new ReglesDuTypeDePartenaire(fonctions, null, null, null, duree, false, null, null, false);
    }

    /** Un mandat terminé, avec un fait de chaque sorte, dans le désordre où les dépôts les rendent. */
    private static HistoriqueDesEchanges complet() {
        Mandat confie = mandat(new UUID(9, 1), EESAD);
        Mandat termine = confie.terminer(new Mandat.Fin("inf.gagnon", a(90), "Service terminé"));
        PieceDeposeeParLePartenaire depot = PieceDeposeeParLePartenaire.deposer(new UUID(10, 1), confie,
                PieceDeposeeParLePartenaire.Fichier.recu("Rapport de visite", "r.pdf", "application/pdf", PDF),
                new Analyse(EtatDAnalyse.SAIN, null), new PieceDeposeeParLePartenaire.Trace("eesad.julie", a(40)));
        PieceDeposeeParLePartenaire refuse = PieceDeposeeParLePartenaire.deposer(new UUID(10, 2), confie,
                        PieceDeposeeParLePartenaire.Fichier.recu("Photo", "p.pdf", "application/pdf", PDF),
                        new Analyse(EtatDAnalyse.SAIN, null), new PieceDeposeeParLePartenaire.Trace("eesad.julie", a(41)))
                .refuser("Illisible", "inf.gagnon", a(46));
        Signalement signalement = new Signalement(new UUID(11, 1), confie.identifiant(),
                new IdentifiantValeur(new UUID(1, 2)), "Chute sans blessure", "eesad.julie", a(30), Optional.empty())
                .prendreEnCharge(new Signalement.PriseEnCharge("inf.gagnon", a(35), "Visite de l'ergothérapeute"));
        PartageDePiece partage = new PartageDePiece(new UUID(12, 1), ICI, confie.identifiant(), EESAD, LOUISE, PIECE,
                "inf.gagnon", a(10), Optional.empty())
                .retirer(new PartageDePiece.Retrait("inf.gagnon", a(60), "Ordonnance remplacée"));
        PartageDePiece sansTitre = new PartageDePiece(new UUID(12, 2), ICI, confie.identifiant(), EESAD, LOUISE,
                new UUID(6, 2), "inf.gagnon", a(11), Optional.empty());
        List<MessageDeMandat> messages = List.of(
                new MessageDeMandat(new UUID(13, 2), confie.identifiant(), "eesad.julie", CoteDeLEchange.PARTENAIRE,
                        a(25), "Bien reçu"),
                new MessageDeMandat(new UUID(13, 1), confie.identifiant(), "inf.gagnon", CoteDeLEchange.ETABLISSEMENT,
                        a(20), "Premier bain mardi"));
        Map<UUID, String> titres = Map.of(PIECE, "Ordonnance");
        return HistoriqueDesEchanges.vide().avec(proposee(-30, EESAD))
                .avecLeMandat(new HistoriqueDesEchanges.FaitsDuMandat(termine, messages, List.of(signalement),
                        List.of(partage, sansTitre), List.of(depot.accepter(PIECE, new UUID(14, 1), "inf.gagnon", a(45)),
                        refuse)), piece -> Optional.ofNullable(titres.get(piece)))
                .avec(new EchangeAvecUnPartenaire(a(-20), NatureDEchange.ORIENTATION_ACCEPTEE, "eesad.julie",
                        CoteDeLEchange.PARTENAIRE, EESAD, SAD, Optional.empty(), Optional.empty()));
    }

    @Nested
    @DisplayName("Chronologie de l'établissement")
    class DeLEtablissement {

        @Test
        @DisplayName("une seule chronologie, du plus ancien au plus récent : qui, de quel côté, quoi")
        void chronologie() {
            List<EchangeAvecUnPartenaire> lignes = complet().chronologie();

            assertThat(lignes).extracting(EchangeAvecUnPartenaire::nature).containsExactly(
                    NatureDEchange.ORIENTATION_PROPOSEE, NatureDEchange.ORIENTATION_ACCEPTEE,
                    NatureDEchange.PIECE_PARTAGEE, NatureDEchange.PIECE_PARTAGEE, NatureDEchange.MESSAGE,
                    NatureDEchange.MESSAGE, NatureDEchange.SIGNALEMENT, NatureDEchange.SIGNALEMENT_PRIS_EN_CHARGE,
                    NatureDEchange.PIECE_DEPOSEE, NatureDEchange.PIECE_DEPOSEE, NatureDEchange.PIECE_ACCEPTEE,
                    NatureDEchange.PIECE_REFUSEE, NatureDEchange.PARTAGE_RETIRE, NatureDEchange.MANDAT_TERMINE);
            assertThat(lignes).extracting(EchangeAvecUnPartenaire::cote).containsExactly(
                    CoteDeLEchange.ETABLISSEMENT, CoteDeLEchange.PARTENAIRE, CoteDeLEchange.ETABLISSEMENT,
                    CoteDeLEchange.ETABLISSEMENT, CoteDeLEchange.ETABLISSEMENT, CoteDeLEchange.PARTENAIRE,
                    CoteDeLEchange.PARTENAIRE, CoteDeLEchange.ETABLISSEMENT, CoteDeLEchange.PARTENAIRE,
                    CoteDeLEchange.PARTENAIRE, CoteDeLEchange.ETABLISSEMENT, CoteDeLEchange.ETABLISSEMENT,
                    CoteDeLEchange.ETABLISSEMENT, CoteDeLEchange.ETABLISSEMENT);
            assertThat(lignes).extracting(ligne -> ligne.contenu().orElse(null)).containsExactly("Aide au bain", null,
                    "Ordonnance", null, "Premier bain mardi", "Bien reçu", "Chute sans blessure",
                    "Visite de l'ergothérapeute", "Rapport de visite", "Photo", null, "Illisible",
                    "Ordonnance remplacée", "Service terminé");
            assertThat(lignes.get(4).auteur()).isEqualTo("inf.gagnon");
            assertThat(lignes.get(5).auteur()).isEqualTo("eesad.julie");
            assertThat(lignes.get(0).mandat()).isEmpty();
            assertThat(lignes.get(13).mandat()).contains(new UUID(9, 1));
            assertThat(lignes).allSatisfy(ligne -> {
                assertThat(ligne.partenaire()).isEqualTo(EESAD);
                assertThat(ligne.equipe()).isEqualTo(SAD);
            });
        }

        @Test
        @DisplayName("sans consentement au partage, chaque échange reste, son contenu caché")
        void sansContenu() {
            assertThat(complet().chronologieSansContenu()).hasSize(14)
                    .allSatisfy(ligne -> assertThat(ligne.contenu()).isEmpty());
        }

        @Test
        @DisplayName("un historique vide ne dit rien; chaque ajout rend un nouvel historique")
        void immuable() {
            HistoriqueDesEchanges vide = HistoriqueDesEchanges.vide();
            HistoriqueDesEchanges un = vide.avec(proposee(0, EESAD));

            assertThat(vide.chronologie()).isEmpty();
            assertThat(un.chronologie()).hasSize(1);
            assertThatThrownBy(() -> vide.avec(null)).isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> vide.avecLeMandat(new HistoriqueDesEchanges.FaitsDuMandat(
                    mandat(new UUID(9, 1), EESAD), List.of(), List.of(), List.of(), List.of()), null))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new HistoriqueDesEchanges.FaitsDuMandat(null, List.of(), List.of(), List.of(),
                    List.of())).isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("Chronologie du portail")
    class AuPortail {

        private static final Set<FonctionDuPortail> TOUTES = EnumSet.allOf(FonctionDuPortail.class);

        @Test
        @DisplayName("le partenaire ne lit que ses propres échanges")
        void bornee() {
            HistoriqueDesEchanges deux = complet().avec(proposee(-10, AUTRE)).avecLeMandat(
                    new HistoriqueDesEchanges.FaitsDuMandat(mandat(new UUID(9, 2), AUTRE), List.of(new MessageDeMandat(
                            new UUID(13, 9), new UUID(9, 2), "autre.paul", CoteDeLEchange.PARTENAIRE, a(5), "Secret")),
                            List.of(), List.of(), List.of()), piece -> Optional.empty());

            assertThat(deux.chronologie()).hasSize(16);
            assertThat(deux.auPortail(EESAD, regles(TOUTES, Optional.empty()), true, a(100))).hasSize(14)
                    .allSatisfy(ligne -> assertThat(ligne.partenaire()).isEqualTo(EESAD));
            assertThat(deux.auPortail(AUTRE, regles(TOUTES, Optional.empty()), true, a(100)))
                    .extracting(ligne -> ligne.contenu().orElse(null)).containsExactly("Aide au bain", "Secret");
            assertThatThrownBy(() -> deux.auPortail(null, regles(TOUTES, Optional.empty()), true, a(100)))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("seules les fonctions que son type ouvre; la fin du mandat se voit toujours")
        void fonctionsOuvertes() {
            List<EchangeAvecUnPartenaire> lignes = complet().auPortail(EESAD,
                    regles(EnumSet.of(FonctionDuPortail.MESSAGES), Optional.empty()), true, a(100));

            assertThat(lignes).extracting(EchangeAvecUnPartenaire::nature).containsExactly(NatureDEchange.MESSAGE,
                    NatureDEchange.MESSAGE, NatureDEchange.MANDAT_TERMINE);
        }

        @Test
        @DisplayName("contenu caché sans consentement, ou sur un mandat sorti de la durée de son type")
        void contenuCache() {
            ReglesDuTypeDePartenaire unJour = regles(TOUTES, Optional.of(1));

            assertThat(complet().auPortail(EESAD, regles(TOUTES, Optional.empty()), false, a(100)))
                    .allSatisfy(ligne -> assertThat(ligne.contenu()).isEmpty());
            assertThat(complet().auPortail(EESAD, unJour, true, a(100)))
                    .filteredOn(ligne -> ligne.contenu().isPresent())
                    .extracting(EchangeAvecUnPartenaire::nature).hasSize(11);
            List<EchangeAvecUnPartenaire> horsDuree = complet().auPortail(EESAD, unJour, true,
                    CONFIE.plus(Duration.ofDays(2)));
            assertThat(horsDuree).hasSize(14);
            assertThat(horsDuree).filteredOn(ligne -> ligne.contenu().isPresent())
                    .extracting(EchangeAvecUnPartenaire::nature).containsExactly(NatureDEchange.ORIENTATION_PROPOSEE);
        }
    }

    @Nested
    @DisplayName("Échange")
    class Echange {

        @Test
        @DisplayName("un échange dit quand, quoi, qui, de quel côté, avec quel partenaire et pour quelle équipe")
        void complet() {
            EchangeAvecUnPartenaire vide = new EchangeAvecUnPartenaire(CONFIE, NatureDEchange.COMMENTAIRE, "a",
                    CoteDeLEchange.PARTENAIRE, EESAD, SAD, null, Optional.of("  "));
            assertThat(vide.mandat()).isEmpty();
            assertThat(vide.contenu()).isEmpty();
            assertThat(new EchangeAvecUnPartenaire(CONFIE, NatureDEchange.COMMENTAIRE, "a", CoteDeLEchange.PARTENAIRE,
                    EESAD, SAD, Optional.empty(), null).contenu()).isEmpty();

            List<Runnable> incomplets = List.of(
                    () -> new EchangeAvecUnPartenaire(null, NatureDEchange.COMMENTAIRE, "a", CoteDeLEchange.PARTENAIRE,
                            EESAD, SAD, null, null),
                    () -> new EchangeAvecUnPartenaire(CONFIE, null, "a", CoteDeLEchange.PARTENAIRE, EESAD, SAD, null,
                            null),
                    () -> new EchangeAvecUnPartenaire(CONFIE, NatureDEchange.COMMENTAIRE, null,
                            CoteDeLEchange.PARTENAIRE, EESAD, SAD, null, null),
                    () -> new EchangeAvecUnPartenaire(CONFIE, NatureDEchange.COMMENTAIRE, " ",
                            CoteDeLEchange.PARTENAIRE, EESAD, SAD, null, null),
                    () -> new EchangeAvecUnPartenaire(CONFIE, NatureDEchange.COMMENTAIRE, "a", null, EESAD, SAD, null,
                            null),
                    () -> new EchangeAvecUnPartenaire(CONFIE, NatureDEchange.COMMENTAIRE, "a",
                            CoteDeLEchange.PARTENAIRE, null, SAD, null, null),
                    () -> new EchangeAvecUnPartenaire(CONFIE, NatureDEchange.COMMENTAIRE, "a",
                            CoteDeLEchange.PARTENAIRE, EESAD, null, null, null));
            assertThat(incomplets).allSatisfy(incomplet -> assertThatThrownBy(incomplet::run)
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("dit quand, quoi, qui"));
        }

        @Test
        @DisplayName("chaque nature dit la fonction du portail qu'elle suppose; la fin du mandat n'en suppose aucune")
        void fonctions() {
            assertThat(NatureDEchange.COMMENTAIRE.fonction()).contains(FonctionDuPortail.ORIENTATIONS);
            assertThat(NatureDEchange.PIECE_REFUSEE.fonction()).contains(FonctionDuPortail.DEPOT_DE_PIECES);
            assertThat(NatureDEchange.PARTAGE_RETIRE.fonction()).contains(FonctionDuPortail.PIECES_PARTAGEES);
            assertThat(NatureDEchange.SIGNALEMENT_PRIS_EN_CHARGE.fonction()).contains(FonctionDuPortail.SIGNALEMENTS);
            assertThat(NatureDEchange.MANDAT_TERMINE.fonction()).isEmpty();
        }
    }
}
