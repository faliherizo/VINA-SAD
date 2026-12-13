package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.continuite.ElementDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.NatureDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.TransfertDeCharge;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Un élément d'un transfert de charge, à son rang (critères 5.11 et 5.12, Liquibase 090 et 102), en ajout seul. */
@Entity
@Immutable
@Table(name = "element_transfere")
public class ElementTransfereJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "transfert_id", nullable = false)
    private UUID transfert;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id")
    private UUID usagerId;

    @Column(name = "rang", nullable = false)
    private int rang;

    @Enumerated(EnumType.STRING)
    @Column(name = "nature", length = 16, nullable = false)
    private NatureDeCharge nature;

    @Column(name = "element_id", nullable = false)
    private UUID element;

    @Column(name = "libelle", length = 500, nullable = false)
    private String libelle;

    @Column(name = "empechement", length = 500)
    private String empechement;

    protected ElementTransfereJpa() {
    }

    static ElementTransfereJpa de(UUID ligne, TransfertDeCharge transfert, int rang) {
        ElementDeCharge element = transfert.elements().get(rang - 1);
        ElementTransfereJpa fiche = new ElementTransfereJpa();
        fiche.identifiant = ligne;
        fiche.transfert = transfert.identifiant();
        fiche.etablissement = transfert.etablissement().code();
        fiche.usagerId = element.usager().map(IdentifiantUsager::valeur).orElse(null);
        fiche.rang = rang;
        fiche.nature = element.nature();
        fiche.element = element.identifiant();
        fiche.libelle = element.libelle();
        fiche.empechement = element.empechement().orElse(null);
        return fiche;
    }

    UUID transfert() {
        return transfert;
    }

    ElementDeCharge versDomaine() {
        return new ElementDeCharge(nature, element, Optional.ofNullable(usagerId).map(IdentifiantUsager::new), libelle,
                Optional.ofNullable(empechement));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
