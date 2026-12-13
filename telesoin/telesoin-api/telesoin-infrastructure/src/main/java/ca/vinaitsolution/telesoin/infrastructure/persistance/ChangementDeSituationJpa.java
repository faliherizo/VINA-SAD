package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.ChangementDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.NatureDeSituation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un changement de situation reçu d'une interface HL7 (critère 5.4, ADR-0063, Liquibase 107), en ajout seul : sa
 * décision, son annulation et la prise en acte de celle-ci s'inscrivent chacune dans sa table.
 */
@Entity
@Immutable
@Table(name = "changement_de_situation")
public class ChangementDeSituationJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "nature", length = 32, nullable = false)
    private String nature;

    @Column(name = "survenue", nullable = false)
    private Instant survenue;

    @Column(name = "message_id", nullable = false)
    private UUID message;

    @Column(name = "source", length = 199, nullable = false)
    private String source;

    @Column(name = "signale_le", nullable = false)
    private Instant signaleLe;

    @Column(name = "sejour", length = 199, nullable = false)
    private String sejour;

    protected ChangementDeSituationJpa() {
    }

    static ChangementDeSituationJpa de(ChangementDeSituation changement) {
        ChangementDeSituationJpa ligne = new ChangementDeSituationJpa();
        ligne.identifiant = changement.identifiant();
        ligne.etablissement = changement.etablissement().code();
        ligne.usager = changement.usager().valeur();
        ligne.nature = changement.nature().name();
        ligne.survenue = changement.survenue();
        ligne.message = changement.signalement().message();
        ligne.source = changement.signalement().source();
        ligne.signaleLe = changement.signalement().le();
        ligne.sejour = changement.signalement().sejour();
        return ligne;
    }

    /**
     * Le changement, dit par le message de ce type ({@code ADT^A03}…, vide s'il est inconnu), avec ce qui l'a suivi.
     */
    ChangementDeSituation versDomaine(String typeDeMessage, Optional<ChangementDeSituation.Decision> decision,
                                      Optional<ChangementDeSituation.Annulation> annulation) {
        String evenement = typeDeMessage == null ? "" : typeDeMessage.substring(typeDeMessage.indexOf('^') + 1);
        return new ChangementDeSituation(identifiant, new IdentifiantEtablissement(etablissement),
                new IdentifiantUsager(usager), NatureDeSituation.valueOf(nature), survenue,
                new ChangementDeSituation.Signalement(message, source, signaleLe, evenement, sejour), decision,
                annulation);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
