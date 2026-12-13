package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import ca.vinaitsolution.telesoin.domain.planification.Retrait;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hibernate.annotations.DynamicUpdate;

/**
 * Une occurrence d'intervention (critères 5.2, 5.3, 5.8; Liquibase 086, 090) : la seule ligne de la planification qui
 * se met à jour — sa période quand elle se déplace, son annulation, sa suspension. Ses participants, leurs retraits et
 * ses déplacements s'ajoutent à côté. Seules les colonnes changées s'écrivent ({@link DynamicUpdate}).
 */
@Entity
@DynamicUpdate
@Table(name = "occurrence_intervention")
public class OccurrenceDInterventionJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "intervention_id", nullable = false)
    private UUID intervention;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "equipe_id", nullable = false)
    private UUID equipe;

    @Column(name = "usager_id")
    private UUID usager;

    @Column(name = "jour", nullable = false)
    private LocalDate jour;

    @Column(name = "debut", nullable = false)
    private Instant debut;

    @Column(name = "fin", nullable = false)
    private Instant fin;

    @Column(name = "deplacee", nullable = false)
    private boolean deplacee;

    @Column(name = "annulee_par", length = 128)
    private String annuleePar;

    @Column(name = "annulee_a")
    private Instant annuleeA;

    @Column(name = "motif_annulation", length = 512)
    private String motifAnnulation;

    @Column(name = "suspension_id")
    private UUID suspension;

    protected OccurrenceDInterventionJpa() {
    }

    /** La ligne d'une occurrence nouvellement planifiée, telle qu'elle est prévue : ni annulée, ni suspendue. */
    static OccurrenceDInterventionJpa de(OccurrenceDIntervention occurrence) {
        OccurrenceDInterventionJpa ligne = new OccurrenceDInterventionJpa();
        ligne.identifiant = occurrence.identifiant();
        ligne.intervention = occurrence.intervention();
        ligne.etablissement = occurrence.etablissement().code();
        ligne.equipe = occurrence.equipe().valeur();
        ligne.usager = occurrence.usager().map(IdentifiantUsager::valeur).orElse(null);
        ligne.jour = occurrence.jour();
        ligne.debut = occurrence.periode().debut();
        ligne.fin = occurrence.periode().fin();
        ligne.deplacee = occurrence.deplacee();
        return ligne;
    }

    /** Reporte l'état de l'occurrence : jour, période, déplacement, annulation et suspension. */
    void appliquer(OccurrenceDIntervention occurrence) {
        jour = occurrence.jour();
        debut = occurrence.periode().debut();
        fin = occurrence.periode().fin();
        deplacee = occurrence.deplacee();
        Optional<Annulation> annulation = occurrence.annulationEventuelle();
        annuleePar = annulation.map(Annulation::par).orElse(null);
        annuleeA = annulation.map(Annulation::le).orElse(null);
        motifAnnulation = annulation.map(Annulation::motif).orElse(null);
        suspension = occurrence.suspension();
    }

    UUID identifiant() {
        return identifiant;
    }

    /** L'occurrence, ses participants actuels — sans ceux qu'on a remplacés — et ses retraits. */
    OccurrenceDIntervention versDomaine(List<Participant> participants, List<Retrait> retraits) {
        Set<String> retires = retraits.stream().map(Retrait::intervenant).collect(Collectors.toSet());
        Annulation annulation = annuleePar == null ? null : new Annulation(annuleePar, annuleeA, motifAnnulation);
        return new OccurrenceDIntervention(identifiant, intervention, new IdentifiantEtablissement(etablissement),
                new IdentifiantEquipe(equipe), Optional.ofNullable(usager).map(IdentifiantUsager::new), jour,
                new Intervalle(debut, fin), deplacee, annulation, participants.stream()
                .filter(participant -> !retires.contains(participant.intervenant())).toList(), suspension, retraits);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
