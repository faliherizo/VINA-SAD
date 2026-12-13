package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.ContactDEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;
import org.hibernate.annotations.Immutable;

/**
 * Un contact de l'organisme, à son rang dans la liste de l'établissement (DYN-SA-01, US-548, Liquibase 198). La liste se
 * remplace d'un bloc : une ligne n'est jamais modifiée, seulement retirée avec les autres puis réinscrite.
 */
@Entity
@Immutable
@Table(name = "contact_etablissement")
@IdClass(ContactDEtablissementJpa.Cle.class)
public class ContactDEtablissementJpa extends EntiteAIdentifiantAttribue<ContactDEtablissementJpa.Cle> {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "fonction", length = 80, nullable = false)
    private String fonction;

    @Column(name = "nom", length = 120, nullable = false)
    private String nom;

    @Column(name = "courriel", length = 254, nullable = false)
    private String courriel;

    @Column(name = "telephone", length = 30)
    private String telephone;

    protected ContactDEtablissementJpa() {
    }

    /** Le contact à ce rang (à partir de 1) de la liste de l'établissement. */
    static ContactDEtablissementJpa de(IdentifiantEtablissement etablissement, int rang,
                                       ContactDEtablissement contact) {
        ContactDEtablissementJpa ligne = new ContactDEtablissementJpa();
        ligne.etablissement = etablissement.code();
        ligne.rang = rang;
        ligne.fonction = contact.fonction();
        ligne.nom = contact.nom();
        ligne.courriel = contact.courriel();
        ligne.telephone = contact.telephone();
        return ligne;
    }

    ContactDEtablissement versDomaine() {
        return new ContactDEtablissement(fonction, nom, courriel, telephone);
    }

    @Override
    public Cle getId() {
        return new Cle(etablissement, rang);
    }

    /** Clé composite : l'établissement et le rang du contact dans sa liste. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private int rang;

        public Cle() {
        }

        Cle(String etablissement, int rang) {
            this.etablissement = etablissement;
            this.rang = rang;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement) && rang == cle.rang;
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, rang);
        }
    }
}
