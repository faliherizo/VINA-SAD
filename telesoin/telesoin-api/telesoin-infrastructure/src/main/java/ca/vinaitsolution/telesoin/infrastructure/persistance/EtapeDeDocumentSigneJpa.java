package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.signature.DossierDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EtapeDuCircuit;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Une étape du circuit figée sur un document signé (Liquibase 212, ADR-0173), en ajout seul. */
@Entity
@Immutable
@Table(name = "etape_de_document_signe")
@IdClass(RangDansLeCircuit.class)
public class EtapeDeDocumentSigneJpa extends EtapeDuCircuitEnBase {

    @Id
    @Column(name = "document_signe")
    private UUID porteur;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    protected EtapeDeDocumentSigneJpa() {
    }

    static EtapeDeDocumentSigneJpa de(DossierDeSignature.Signe document, EtapeDuCircuit etape) {
        EtapeDeDocumentSigneJpa ligne = new EtapeDeDocumentSigneJpa();
        ligne.porteur = document.identifiant();
        ligne.rang = etape.rang();
        ligne.etablissement = document.etablissement().code();
        ligne.usagerId = document.usager().valeur();
        ligne.decrire(etape);
        return ligne;
    }

    @Override
    UUID porteur() {
        return porteur;
    }

    @Override
    int rang() {
        return rang;
    }
}
