package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partenaire.CoteDeLEchange;
import ca.vinaitsolution.telesoin.domain.partenaire.MessageDeMandat;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un message échangé sous un mandat (critère 8.4; ADR-0047, Liquibase 092), en ajout seul : il porte l'établissement
 * et l'usager de son mandat.
 */
@Entity
@Immutable
@Table(name = "mandat_message")
public class MessageDeMandatJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "mandat_id", nullable = false)
    private UUID mandat;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Enumerated(EnumType.STRING)
    @Column(name = "cote", length = 16, nullable = false)
    private CoteDeLEchange cote;

    @Column(name = "ecrit_le", nullable = false)
    private Instant ecritLe;

    @Column(name = "texte", length = 2000, nullable = false)
    private String texte;

    protected MessageDeMandatJpa() {
    }

    /** Le message, rangé sous l'établissement et l'usager de son mandat. */
    static MessageDeMandatJpa de(MandatJpa mandat, MessageDeMandat message) {
        MessageDeMandatJpa ligne = new MessageDeMandatJpa();
        ligne.identifiant = message.identifiant();
        ligne.mandat = mandat.getId();
        ligne.etablissement = mandat.etablissement();
        ligne.usager = mandat.usager();
        ligne.auteur = message.auteur();
        ligne.cote = message.cote();
        ligne.ecritLe = message.ecritLe();
        ligne.texte = message.texte();
        return ligne;
    }

    MessageDeMandat versDomaine() {
        return new MessageDeMandat(identifiant, mandat, auteur, cote, ecritLe, texte);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
