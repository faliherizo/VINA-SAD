package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.signature.Etape;
import ca.vinaitsolution.telesoin.domain.signature.EtapeDuCircuit;
import ca.vinaitsolution.telesoin.domain.signature.GroupeDeSignataires;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;
import java.util.UUID;

/**
 * Ce qu'une étape de circuit de signature range, commun aux étapes des règles et à celles figées sur un document
 * signé (Liquibase 212, ADR-0173) : mêmes colonnes, mêmes valeurs. La clé — le porteur du circuit et le rang — est
 * déclarée par chaque table, sous le nom de sa colonne.
 */
@MappedSuperclass
public abstract class EtapeDuCircuitEnBase extends EntiteAIdentifiantAttribue<RangDansLeCircuit> {

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", length = 16, nullable = false)
    private Etape nature;

    @Enumerated(EnumType.STRING)
    @Column(name = "groupe_nature", length = 8, nullable = false)
    private GroupeDeSignataires.Nature groupeNature;

    @Column(name = "groupe", length = 40, nullable = false)
    private String groupe;

    @Column(name = "signatures_requises", nullable = false)
    private int signaturesRequises;

    protected void decrire(EtapeDuCircuit etape) {
        nature = etape.nature();
        groupeNature = etape.groupe().nature();
        groupe = etape.groupe().code();
        signaturesRequises = etape.signaturesRequises();
    }

    /** Le porteur du circuit : la version de règle ou le document signé. */
    abstract UUID porteur();

    abstract int rang();

    EtapeDuCircuit versDomaine() {
        return new EtapeDuCircuit(rang(), nature, new GroupeDeSignataires(groupeNature, groupe), signaturesRequises);
    }

    @Override
    public RangDansLeCircuit getId() {
        return new RangDansLeCircuit(porteur(), rang());
    }
}
