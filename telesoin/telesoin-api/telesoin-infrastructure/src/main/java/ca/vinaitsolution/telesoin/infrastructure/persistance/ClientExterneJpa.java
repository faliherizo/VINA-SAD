package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne;
import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne.Revocation;
import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne.Trace;
import ca.vinaitsolution.telesoin.domain.clientexterne.IdentifiantDeClient;
import ca.vinaitsolution.telesoin.domain.clientexterne.ScopeDEchange;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hibernate.annotations.Immutable;

/**
 * Un client de l'API d'échange externe (ADR-0096, Liquibase 137), en ajout seul. Son identifiant de client est unique
 * sur toute la plateforme ({@code uq_client_externe_identifiant_de_client}); le rang, attribué par la base, départage
 * deux enregistrements du même instant.
 */
@Entity
@Immutable
@Table(name = "client_externe")
public class ClientExterneJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "rang", insertable = false, updatable = false)
    private Long rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "identifiant_de_client", length = 255, nullable = false)
    private String identifiantDeClient;

    @Column(name = "compte", length = 128, nullable = false)
    private String compte;

    /** Les scopes accordés, triés et séparés par une espace. */
    @Column(name = "scopes", length = 500, nullable = false)
    private String scopes;

    @Column(name = "liaison_au_certificat", nullable = false)
    private boolean liaisonAuCertificat;

    @Column(name = "enregistre_par", length = 128, nullable = false)
    private String enregistrePar;

    @Column(name = "enregistre_le", nullable = false)
    private Instant enregistreLe;

    protected ClientExterneJpa() {
    }

    static ClientExterneJpa de(ClientExterne client) {
        ClientExterneJpa ligne = new ClientExterneJpa();
        ligne.identifiant = client.identifiant();
        ligne.etablissement = client.etablissement().code();
        ligne.identifiantDeClient = client.client().valeur();
        ligne.compte = client.compte();
        ligne.scopes = client.scopes().stream().sorted().map(ScopeDEchange::code).collect(Collectors.joining(" "));
        ligne.liaisonAuCertificat = client.liaisonAuCertificat();
        ligne.enregistrePar = client.enregistrement().par();
        ligne.enregistreLe = client.enregistrement().le();
        return ligne;
    }

    /** Le client, révoqué si sa révocation est donnée. */
    ClientExterne versDomaine(RevocationDeClientExterneJpa revocation) {
        Optional<Revocation> revoque = Optional.ofNullable(revocation).map(RevocationDeClientExterneJpa::versDomaine);
        return new ClientExterne(identifiant, new IdentifiantEtablissement(etablissement),
                new IdentifiantDeClient(identifiantDeClient), compte,
                Arrays.stream(scopes.split(" ")).map(ScopeDEchange::deCode).flatMap(Optional::stream)
                        .collect(Collectors.toSet()),
                liaisonAuCertificat, new Trace(enregistrePar, enregistreLe), revoque);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
