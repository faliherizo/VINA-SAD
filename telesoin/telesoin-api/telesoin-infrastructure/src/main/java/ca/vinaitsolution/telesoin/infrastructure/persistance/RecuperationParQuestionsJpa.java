package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Questions de récupération d'un compte, telles que la base les porte.
 *
 * <p>Le compteur de tentatives est l'entité ; les questions sont une <strong>collection
 * d'éléments</strong>, non des entités filles. Elles n'ont aucune identité propre — une question
 * n'est qu'un énoncé et une empreinte — et se remplacent en bloc quand on redéfinit.
 *
 * <p>La première version les mappait en entités liées par une colonne de jointure. Hibernate
 * tentait alors, au remplacement, de mettre {@code compte} à nul pour détacher les anciennes — or
 * cette colonne appartient à la clé primaire, et la base refusait. Une collection d'éléments
 * supprime les lignes au lieu de les détacher, ce qui est exactement ce qu'on veut dire.
 *
 * <p>{@code @OrderColumn} porte le rang : l'ordre n'est pas cosmétique, c'est celui dans lequel la
 * personne répondra. Un ordre indéterminé ferait comparer chaque réponse à la mauvaise empreinte —
 * un échec parfaitement inexplicable pour elle.
 */
@Entity
@Table(name = "recuperation_par_questions")
public class RecuperationParQuestionsJpa {

    @Id
    @Column(name = "compte")
    private String compte;

    @Column(name = "echecs_consecutifs", nullable = false)
    private int echecsConsecutifs;

    @Column(name = "verrouille_jusqua")
    private Instant verrouilleJusqua;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "question_de_recuperation", joinColumns = @JoinColumn(name = "compte"))
    @OrderColumn(name = "rang")
    private List<QuestionEmbarquee> questions = new ArrayList<>();

    protected RecuperationParQuestionsJpa() {
    }

    public RecuperationParQuestionsJpa(String compte, int echecsConsecutifs,
                                       Instant verrouilleJusqua,
                                       List<QuestionEmbarquee> questions) {
        this.compte = compte;
        this.echecsConsecutifs = echecsConsecutifs;
        this.verrouilleJusqua = verrouilleJusqua;
        this.questions = new ArrayList<>(questions);
    }

    public String compte() {
        return compte;
    }

    public int echecsConsecutifs() {
        return echecsConsecutifs;
    }

    public Instant verrouilleJusqua() {
        return verrouilleJusqua;
    }

    public List<QuestionEmbarquee> questions() {
        return List.copyOf(questions);
    }

    /** Un énoncé et l'empreinte de sa réponse. La réponse elle-même n'existe nulle part. */
    @Embeddable
    public static class QuestionEmbarquee {

        @Column(name = "enonce", nullable = false)
        private String enonce;

        @Column(name = "empreinte_reponse", nullable = false)
        private String empreinteReponse;

        protected QuestionEmbarquee() {
        }

        public QuestionEmbarquee(String enonce, String empreinteReponse) {
            this.enonce = enonce;
            this.empreinteReponse = empreinteReponse;
        }

        public String enonce() {
            return enonce;
        }

        public String empreinteReponse() {
            return empreinteReponse;
        }
    }
}
