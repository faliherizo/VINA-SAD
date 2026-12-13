package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.soutien.ActeDuSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.PorteeDuSoutien;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Un acte fait sous un accès de soutien (critère 16.7, Liquibase 083), en ajout seul. */
@Entity
@Immutable
@Table(name = "acte_sous_acces_de_soutien")
public class ActeSousAccesDeSoutienJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "acces", nullable = false)
    private UUID acces;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "portee", length = 16, nullable = false)
    private String portee;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "survenu_le", nullable = false)
    private Instant survenuLe;

    protected ActeSousAccesDeSoutienJpa() {
    }

    static ActeSousAccesDeSoutienJpa de(ActeDuSoutien acte) {
        ActeSousAccesDeSoutienJpa ligne = new ActeSousAccesDeSoutienJpa();
        ligne.identifiant = acte.identifiant();
        ligne.acces = acte.acces();
        ligne.etablissement = acte.etablissement().code();
        ligne.portee = acte.portee().name();
        ligne.auteur = acte.auteur();
        ligne.survenuLe = acte.survenuLe();
        return ligne;
    }

    ActeDuSoutien versDomaine() {
        return new ActeDuSoutien(identifiant, acces, new IdentifiantEtablissement(etablissement),
                PorteeDuSoutien.valueOf(portee), auteur, survenuLe);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
