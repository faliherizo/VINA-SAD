package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Second facteur d'un compte, tel que la base le porte.
 *
 * <p>Les codes de secours sont une collection d'éléments plutôt qu'une entité à part : ils n'ont
 * aucune identité propre — un code n'est qu'une empreinte — et se consomment en disparaissant. La
 * suppression de ligne dit exactement cela.
 *
 * <p>Ils sont chargés avec le facteur, non à la demande : on ne lit jamais un second facteur sans
 * avoir besoin de savoir combien de codes il reste, et un chargement différé imposerait une
 * transaction ouverte jusqu'à l'écran.
 */
@Entity
@Table(name = "second_facteur")
public class SecondFacteurJpa {

    @Id
    @Column(name = "compte")
    private String compte;

    @Column(name = "secret", nullable = false)
    private String secret;

    @Column(name = "etat", nullable = false)
    private String etat;

    @Column(name = "dernier_pas")
    private Long dernierPas;

    @Column(name = "echecs_consecutifs", nullable = false)
    private int echecsConsecutifs;

    @Column(name = "verrouille_jusqua")
    private Instant verrouilleJusqua;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "code_de_secours", joinColumns = @JoinColumn(name = "compte"))
    @Column(name = "empreinte", nullable = false)
    private Set<String> empreintesDeSecours = new LinkedHashSet<>();

    protected SecondFacteurJpa() {
    }

    public SecondFacteurJpa(String compte, String secret, String etat, Long dernierPas,
                            int echecsConsecutifs, Instant verrouilleJusqua,
                            Set<String> empreintesDeSecours) {
        this.compte = compte;
        this.secret = secret;
        this.etat = etat;
        this.dernierPas = dernierPas;
        this.echecsConsecutifs = echecsConsecutifs;
        this.verrouilleJusqua = verrouilleJusqua;
        this.empreintesDeSecours = new LinkedHashSet<>(empreintesDeSecours);
    }

    public String compte() {
        return compte;
    }

    public String secret() {
        return secret;
    }

    public String etat() {
        return etat;
    }

    public Long dernierPas() {
        return dernierPas;
    }

    public int echecsConsecutifs() {
        return echecsConsecutifs;
    }

    public Instant verrouilleJusqua() {
        return verrouilleJusqua;
    }

    public Set<String> empreintesDeSecours() {
        return Set.copyOf(empreintesDeSecours);
    }
}
