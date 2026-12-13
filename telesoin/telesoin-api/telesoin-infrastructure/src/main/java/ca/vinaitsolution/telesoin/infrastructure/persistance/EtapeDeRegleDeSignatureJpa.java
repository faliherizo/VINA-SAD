package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.signature.EtapeDuCircuit;
import ca.vinaitsolution.telesoin.domain.signature.RegleDeSignature;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Une étape du circuit d'une version de règle de signature (Liquibase 212, ADR-0173), en ajout seul. */
@Entity
@Immutable
@Table(name = "etape_de_regle_de_signature")
@IdClass(RangDansLeCircuit.class)
public class EtapeDeRegleDeSignatureJpa extends EtapeDuCircuitEnBase {

    @Id
    @Column(name = "regle")
    private UUID porteur;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    protected EtapeDeRegleDeSignatureJpa() {
    }

    static EtapeDeRegleDeSignatureJpa de(RegleDeSignature regle, EtapeDuCircuit etape) {
        EtapeDeRegleDeSignatureJpa ligne = new EtapeDeRegleDeSignatureJpa();
        ligne.porteur = regle.identifiant();
        ligne.rang = etape.rang();
        ligne.etablissement = regle.etablissement().code();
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
