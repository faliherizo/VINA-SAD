package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.FenetreDeReleve;
import ca.vinaitsolution.telesoin.domain.planification.HorairesPlanifies;
import ca.vinaitsolution.telesoin.domain.planification.PageDeReleve;
import ca.vinaitsolution.telesoin.domain.planification.RendezVousPlanifie;
import ca.vinaitsolution.telesoin.domain.planification.StatutAuReleve;
import ca.vinaitsolution.telesoin.domain.planification.TacheAssociee;
import ca.vinaitsolution.telesoin.domain.planification.TachesAssociees;
import ca.vinaitsolution.telesoin.domain.planification.TrancheDeRendezVous;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports du relevé des horaires, {@link HorairesPlanifies} et {@link TachesAssociees} (critère 17.6;
 * ADR-0229, ADR-0230), joué sur chaque SGBD : le rendez-vous dit son jour, sa période, son statut, son équipe, son
 * usager, sa prestation et ses intervenants moins les remplacés; la fenêtre borne les jours; l'ordre est total et les
 * pages ne se recouvrent pas; seules les tâches ouvertes viennent; rien ne franchit l'établissement; des milliers
 * d'identifiants passent sans dépasser la limite de paramètres de SQL Server.
 */
public interface ContratDuReleveDesHoraires extends BaseDuContratJpa {

    LocalDate JOUR = LocalDate.parse("2026-12-12");
    FenetreDeReleve FENETRE = new FenetreDeReleve(JOUR.minusDays(1), JOUR.plusDays(14));

    /** L'adaptateur des horaires de l'application démarrée. */
    HorairesPlanifies horairesPlanifies();

    /** L'adaptateur des tâches de l'application démarrée. */
    TachesAssociees tachesAssociees();

    private HorairesPlanifies horaires() {
        return sousLaPortee(HorairesPlanifies.class, horairesPlanifies());
    }

    private TachesAssociees taches() {
        return sousLaPortee(TachesAssociees.class, tachesAssociees());
    }

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.releve", etablissement, Set.of(), Set.of());
    }

    /** Une équipe, un service, un mode et une priorité de cet établissement. */
    record Cadre(IdentifiantEtablissement etablissement, UUID equipe, IdentifiantValeur service,
                 IdentifiantValeur mode, IdentifiantValeur priorite) {
    }

    private Cadre cadre(IdentifiantEtablissement ici) {
        UUID equipe = UUID.randomUUID();
        jdbcDeLApplication().update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, "
                + "active) values (?, ?, 'UNITE-1', 'Secteur Nord', ?)", dialecte().versBase(equipe), ici.code(),
                Boolean.TRUE);
        return new Cadre(ici, equipe, valeurDeReferentiel(ici, "service-offert", null),
                valeurDeReferentiel(ici, "mode-d-intervention", null),
                valeurDeReferentiel(ici, "priorite-d-intervention", null));
    }

    /** Une intervention et son occurrence de ce jour, à cette heure (UTC), pour 45 minutes. */
    private UUID occurrence(Cadre c, UUID usager, LocalDate jour, int heure, boolean deplacee, boolean annulee) {
        UUID intervention = UUID.randomUUID();
        UUID occurrence = UUID.randomUUID();
        LocalDateTime debut = jour.atTime(heure, 0);
        jdbcDeLApplication().update("insert into intervention_planifiee (identifiant, etablissement, equipe_id, "
                        + "usager_id, service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, "
                        + "fenetre_debut, fenetre_fin, premier_jour, creee_par, creee_a) values (?, ?, ?, ?, ?, ?, ?, "
                        + "'12, rue des Érables', 45, ?, ?, ?, 'essai', ?)", dialecte().versBase(intervention),
                c.etablissement().code(), dialecte().versBase(c.equipe()), uuidOuNul(usager),
                dialecte().versBase(c.service().valeur()),
                dialecte().versBase(c.mode().valeur()), dialecte().versBase(c.priorite().valeur()),
                java.time.LocalTime.of(8, 0), java.time.LocalTime.of(18, 0), jour, debut);
        jdbcDeLApplication().update("insert into occurrence_intervention (identifiant, intervention_id, "
                        + "etablissement, equipe_id, usager_id, jour, debut, fin, deplacee, annulee_par, annulee_a, "
                        + "motif_annulation) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", dialecte().versBase(occurrence),
                dialecte().versBase(intervention), c.etablissement().code(), dialecte().versBase(c.equipe()),
                uuidOuNul(usager), jour, debut, debut.plusMinutes(45), deplacee,
                annulee ? "essai" : null, annulee ? debut : null, annulee ? "Hospitalisation" : null);
        return occurrence;
    }

    /* Un nul sans type ne dit pas au SGBD qu'il vise une colonne UUID (US-609-g). */
    private Object uuidOuNul(UUID valeur) {
        return new org.springframework.jdbc.core.SqlParameterValue(dialecte().typeUuid(),
                valeur == null ? null : dialecte().versBase(valeur));
    }

    private void assigner(Cadre c, UUID occurrence, String intervenant, int minute) {
        jdbcDeLApplication().update("insert into participant_occurrence (identifiant, occurrence_id, etablissement, "
                        + "intervenant, assigne_par, assigne_a) values (?, ?, ?, ?, 'essai', ?)",
                dialecte().versBase(UUID.randomUUID()), dialecte().versBase(occurrence), c.etablissement().code(),
                intervenant, LocalDateTime.of(2026, 12, 1, 8, minute));
    }

    private void remplacer(Cadre c, UUID occurrence, String intervenant, String remplacant) {
        jdbcDeLApplication().update("insert into retrait_participant (identifiant, occurrence_id, etablissement, "
                        + "intervenant, remplacant, motif_valeur_id, retire_par, retire_a) values (?, ?, ?, ?, ?, ?, "
                        + "'essai', ?)", dialecte().versBase(UUID.randomUUID()), dialecte().versBase(occurrence),
                c.etablissement().code(), intervenant, remplacant,
                dialecte().versBase(valeurDeReferentiel(c.etablissement(), "motif-de-transfert", null).valeur()),
                LocalDateTime.of(2026, 12, 2, 8, 0));
    }

    /** Une suspension des services de l'usager qui tient cette occurrence en attente (critère 5.11, ADR-0044). */
    private void suspendre(Cadre c, UUID usager, UUID occurrence) {
        UUID suspension = UUID.randomUUID();
        jdbcDeLApplication().update("insert into suspension_de_services (identifiant, etablissement, usager_id, "
                        + "motif_valeur_id, du, suspendue_par, suspendue_a) values (?, ?, ?, ?, ?, 'essai', ?)",
                dialecte().versBase(suspension), c.etablissement().code(), dialecte().versBase(usager),
                dialecte().versBase(valeurDeReferentiel(c.etablissement(), "motif-de-suspension", null).valeur()),
                JOUR.minusDays(1), LocalDateTime.of(2026, 12, 1, 8, 0));
        jdbcDeLApplication().update("update occurrence_intervention set suspension_id = ? where identifiant = ?",
                dialecte().versBase(suspension), dialecte().versBase(occurrence));
    }

    private void compte(Cadre c, String identifiant, String nom) {
        jdbcDeLApplication().update("insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, "
                        + "nom_affichage, empreinte_mot_de_passe, creee_a) values (?, ?, ?, ?, 'empreinte', ?)",
                identifiant, identifiant, c.etablissement().code(), nom, LocalDateTime.of(2026, 1, 1, 0, 0));
    }

    private void tache(IdentifiantEtablissement ici, UUID usager, String libelle, String etat, int jours,
                       String assigneA) {
        jdbcDeLApplication().update("insert into tache (identifiant, usager_id, etablissement, libelle, echeance, "
                        + "assigne_a, etat, origine, cree_par, creee_a, etat_du_cycle, version_du_cycle) values (?, ?, ?, "
                        + "?, ?, ?, ?, 'MANUELLE', 'essai', ?, ?, 1)", dialecte().versBase(UUID.randomUUID()),
                dialecte().versBase(usager), ici.code(), libelle, JOUR.atStartOfDay().plusDays(jours), assigneA, etat,
                LocalDateTime.of(2026, 12, 1, 8, 0), etat);
    }

    @Test
    @DisplayName("un rendez-vous dit son jour, sa période, son statut, son équipe, sa prestation et ses intervenants")
    default void contenuDUnRendezVous() {
        Cadre c = cadre(etablissementNeuf());
        String suffixe = c.etablissement().code().toLowerCase();
        UUID louise = UUID.randomUUID();
        UUID visite = occurrence(c, louise, JOUR, 14, true, false);
        compte(c, "inf.a." + suffixe, "Julie Tremblay");
        assigner(c, visite, "inf.b." + suffixe, 1);
        assigner(c, visite, "inf.a." + suffixe, 2);
        assigner(c, visite, "inf.c." + suffixe, 3);
        remplacer(c, visite, "inf.c." + suffixe, "inf.b." + suffixe);
        UUID annulee = occurrence(c, null, JOUR, 16, false, true);
        UUID suspendue = occurrence(c, louise, JOUR, 18, false, false);
        suspendre(c, louise, suspendue);

        TrancheDeRendezVous tranche = horaires().tranche(dans(c.etablissement()), FENETRE, new PageDeReleve(0, 10));

        assertThat(tranche.total()).isEqualTo(3);
        RendezVousPlanifie lu = tranche.rendezVous().get(0);
        assertThat(lu.identifiant()).isEqualTo(visite);
        assertThat(lu.jour()).isEqualTo(JOUR);
        assertThat(lu.debut()).isEqualTo(Instant.parse("2026-12-12T14:00:00Z"));
        assertThat(lu.fin()).isEqualTo(Instant.parse("2026-12-12T14:45:00Z"));
        assertThat(lu.statut()).isEqualTo(StatutAuReleve.DEPLACE);
        assertThat(lu.equipe().libelle()).isEqualTo("Secteur Nord");
        assertThat(lu.usager()).contains(new IdentifiantUsager(louise));
        assertThat(lu.prestation()).isEqualTo(new RendezVousPlanifie.Prestation(c.service(), c.mode(),
                "12, rue des Érables"));
        assertThat(lu.affectations()).as("dans l'ordre d'assignation, sans le remplacé").containsExactly(
                new RendezVousPlanifie.Affectation("inf.b." + suffixe, Optional.empty()),
                new RendezVousPlanifie.Affectation("inf.a." + suffixe, Optional.of("Julie Tremblay")));
        assertThat(tranche.rendezVous().get(1).identifiant()).isEqualTo(annulee);
        assertThat(tranche.rendezVous().get(1).statut()).isEqualTo(StatutAuReleve.ANNULE);
        assertThat(tranche.rendezVous().get(1).usager()).isEmpty();
        assertThat(tranche.rendezVous().get(2).identifiant()).isEqualTo(suspendue);
        assertThat(tranche.rendezVous().get(2).statut()).isEqualTo(StatutAuReleve.SUSPENDU);
    }

    @Test
    @DisplayName("la fenêtre borne les jours; l'ordre est total et les pages ne se recouvrent ni ne s'omettent")
    default void fenetreEtPages() {
        Cadre c = cadre(etablissementNeuf());
        List<UUID> dedans = new ArrayList<>(List.of(occurrence(c, null, JOUR, 14, false, false),
                occurrence(c, null, JOUR, 14, false, false), occurrence(c, null, JOUR, 9, false, false),
                occurrence(c, null, FENETRE.du(), 20, false, false), occurrence(c, null, FENETRE.au(), 7, false, false)));
        occurrence(c, null, FENETRE.du().minusDays(1), 12, false, false);
        occurrence(c, null, FENETRE.au().plusDays(1), 12, false, false);

        List<UUID> lus = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            TrancheDeRendezVous tranche = horaires().tranche(dans(c.etablissement()), FENETRE, new PageDeReleve(page, 2));
            assertThat(tranche.total()).isEqualTo(5);
            tranche.rendezVous().forEach(rendezVous -> lus.add(rendezVous.identifiant()));
        }

        assertThat(lus).containsExactlyInAnyOrderElementsOf(dedans).doesNotHaveDuplicates();
        assertThat(lus.get(0)).isEqualTo(dedans.get(3));
        assertThat(lus.get(1)).isEqualTo(dedans.get(2));
        assertThat(lus.subList(2, 4)).as("à heure égale, l'identifiant départage selon l'ordre du SGBD")
                .containsExactlyInAnyOrderElementsOf(dedans.subList(0, 2));
        assertThat(lus.get(4)).isEqualTo(dedans.get(4));
        assertThat(horaires().tranche(dans(c.etablissement()), FENETRE, new PageDeReleve(9, 2)).rendezVous())
                .as("au-delà de la dernière page").isEmpty();
    }

    @Test
    @DisplayName("rien ne franchit l'établissement : ni rendez-vous, ni tâche")
    default void cloisonne() {
        Cadre ici = cadre(etablissementNeuf());
        Cadre ailleurs = cadre(etablissementNeuf());
        UUID louise = UUID.randomUUID();
        occurrence(ici, louise, JOUR, 14, false, false);
        occurrence(ailleurs, louise, JOUR, 15, false, false);
        tache(ici.etablissement(), louise, "Ici", "A_FAIRE", 1, null);
        tache(ailleurs.etablissement(), louise, "Ailleurs", "A_FAIRE", 1, null);

        assertThat(horaires().tranche(dans(ailleurs.etablissement()), FENETRE, new PageDeReleve(0, 10)).total())
                .isOne();
        assertThat(taches().ouvertesDe(dans(ailleurs.etablissement()), List.of(new IdentifiantUsager(louise))))
                .extracting(TacheAssociee::libelle).containsExactly("Ailleurs");
    }

    @Test
    @DisplayName("seules les tâches ouvertes des usagers demandés viennent, par échéance, avec leur porteur")
    default void tachesOuvertes() {
        IdentifiantEtablissement ici = etablissementNeuf();
        UUID louise = UUID.randomUUID();
        UUID paul = UUID.randomUUID();
        tache(ici, louise, "Appeler la fille", "EN_COURS", 3, null);
        tache(ici, louise, "Renouveler l'ordonnance", "A_FAIRE", 1, "inf.a");
        tache(ici, louise, "Déjà faite", "FAITE", 0, null);
        tache(ici, louise, "Écartée", "ANNULEE", 0, null);
        tache(ici, paul, "De Paul", "A_FAIRE", 0, null);

        List<TacheAssociee> lues = taches().ouvertesDe(dans(ici), List.of(new IdentifiantUsager(louise)));

        assertThat(lues).extracting(TacheAssociee::libelle).containsExactly("Renouveler l'ordonnance",
                "Appeler la fille");
        assertThat(lues.get(0).etat()).isEqualTo("A_FAIRE");
        assertThat(lues.get(0).assigneeA()).contains("inf.a");
        assertThat(lues.get(1).assigneeA()).isEmpty();
        assertThat(lues.get(0).echeance()).isEqualTo(JOUR.atStartOfDay().plusDays(1).toInstant(ZoneOffset.UTC));
    }

    @Test
    @DisplayName("des milliers d'usagers se lisent par lots, sans dépasser la limite de paramètres d'un SGBD")
    default void milliersDUsagers() {
        IdentifiantEtablissement ici = etablissementNeuf();
        UUID louise = UUID.randomUUID();
        tache(ici, louise, "La seule", "A_FAIRE", 1, null);
        List<IdentifiantUsager> usagers = new ArrayList<>(IntStream.range(0, 2_500)
                .mapToObj(rang -> new IdentifiantUsager(UUID.randomUUID())).toList());
        usagers.add(new IdentifiantUsager(louise));

        assertThat(taches().ouvertesDe(dans(ici), usagers)).extracting(TacheAssociee::libelle)
                .containsExactly("La seule");
        assertThat(taches().ouvertesDe(dans(ici), List.of())).isEmpty();
    }
}
