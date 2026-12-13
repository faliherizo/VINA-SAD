package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Vue étroite, en lecture seule, d'un message du journal des interfaces (ADR-0063, Liquibase 107) : le seul type du
 * message qu'un changement de situation cite ({@code ADT^A03}…). Le journal lui-même reste écrit par
 * {@code DepotMessagesDInterfaceJdbc}, dont le portage attend l'arbitrage du lot h-12 (inventaire 20, § 2.2); il
 * cédera alors la place à l'entité complète de la table.
 */
@Entity
@Immutable
@Table(name = "message_d_interface")
public class MessageDInterfaceCiteJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "type_de_message", length = 64, nullable = false)
    private String typeDeMessage;

    protected MessageDInterfaceCiteJpa() {
    }
}
