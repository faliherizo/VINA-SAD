package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.EnvoiDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Un envoi de la boîte d'envoi des notifications (ADR-0095, Liquibase 136). Il s'inscrit une fois par (établissement,
 * clé d'idempotence, canal) — {@link EnvoisDeNotificationRepository#deposer} —, puis seuls son état, ses tentatives et
 * sa prochaine tentative changent, par {@link EnvoisDeNotificationRepository#consigner}.
 */
@Entity
@Table(name = "envoi_de_notification")
public class EnvoiDeNotificationJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "destinataire", length = 128, nullable = false, updatable = false)
    private String destinataire;

    @Column(name = "sujet", length = 40, nullable = false, updatable = false)
    private String sujet;

    @Column(name = "canal", length = 16, nullable = false, updatable = false)
    private String canal;

    @Column(name = "cle_d_idempotence", length = 200, nullable = false, updatable = false)
    private String cleDIdempotence;

    @Column(name = "cree_le", nullable = false, updatable = false)
    private Instant creeLe;

    @Column(name = "etat", length = 16, nullable = false)
    private String etat;

    @Column(name = "tentatives", nullable = false)
    private int tentatives;

    @Column(name = "prochaine_tentative", nullable = false)
    private Instant prochaineTentative;

    protected EnvoiDeNotificationJpa() {
    }

    EnvoiDeNotification versDomaine() {
        return new EnvoiDeNotification(new NotificationPoussee(identifiant, new IdentifiantEtablissement(etablissement),
                destinataire, SujetDeNotification.valueOf(sujet), Canal.valueOf(canal), cleDIdempotence, creeLe),
                EnvoiDeNotification.Etat.valueOf(etat), tentatives, prochaineTentative);
    }
}
