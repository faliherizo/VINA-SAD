package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.donnees.DemandeDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.Remise;
import ca.vinaitsolution.telesoin.domain.donnees.TermesDeLaDemande;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Une demande de transmission au registre (FONC-S04, Liquibase 045). Ses termes ne changent jamais après sa
 * consignation : leurs colonnes ne se mettent pas à jour. Seule la remise s'y inscrit, une fois, par la mise à jour
 * conditionnelle de {@link DemandesDeTransmissionRepository#remettre}; la base refuse une remise partielle
 * ({@code ck_demande_remise_complete}).
 */
@Entity
@Table(name = "demande_de_transmission")
public class DemandeDeTransmissionJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "objet", length = 500, nullable = false, updatable = false)
    private String objet;

    @Column(name = "recue_le", nullable = false, updatable = false)
    private LocalDate recueLe;

    @Column(name = "echeance", nullable = false, updatable = false)
    private LocalDate echeance;

    @Column(name = "consignee_par", length = 128, nullable = false, updatable = false)
    private String consigneePar;

    @Column(name = "consignee_a", nullable = false, updatable = false)
    private Instant consigneeA;

    @Column(name = "paquet_remis", insertable = false, updatable = false)
    private UUID paquetRemis;

    @Column(name = "remise_a", insertable = false, updatable = false)
    private Instant remiseA;

    @Column(name = "empreinte_remise", length = 64, insertable = false, updatable = false)
    private String empreinteRemise;

    protected DemandeDeTransmissionJpa() {
    }

    /** La demande telle que consignée, sans remise : la remise s'inscrit ensuite, par la mise à jour conditionnelle. */
    static DemandeDeTransmissionJpa de(DemandeDeTransmission demande) {
        Consignation consignation = demande.consignation();
        TermesDeLaDemande termes = demande.termes();
        DemandeDeTransmissionJpa ligne = new DemandeDeTransmissionJpa();
        ligne.id = consignation.identifiant();
        ligne.etablissement = consignation.etablissement().code();
        ligne.objet = termes.objet();
        ligne.recueLe = termes.recueLe();
        ligne.echeance = termes.echeance();
        ligne.consigneePar = consignation.par();
        ligne.consigneeA = consignation.a();
        return ligne;
    }

    DemandeDeTransmission versDomaine() {
        Optional<Remise> remise = paquetRemis == null ? Optional.empty()
                : Optional.of(new Remise(paquetRemis, remiseA, new Empreinte(empreinteRemise)));
        return new DemandeDeTransmission(
                new Consignation(id, new IdentifiantEtablissement(etablissement), consigneePar, consigneeA),
                new TermesDeLaDemande(objet, recueLe, echeance), remise);
    }

    @Override
    public UUID getId() {
        return id;
    }
}
