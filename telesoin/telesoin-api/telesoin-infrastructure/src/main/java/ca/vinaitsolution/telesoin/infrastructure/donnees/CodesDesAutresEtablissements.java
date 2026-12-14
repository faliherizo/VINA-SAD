package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.persistance.CodesDesAutresEtablissementsRepository;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/**
 * Les codes de protocole et de questionnaire que possèdent d'autres établissements (critère 13.9, ADR-0090, ADR-0230) :
 * l'export n'emporte pas, et la destruction n'efface pas, les règles d'un code qu'un autre établissement partage.
 *
 * <p>Sous le cloisonnement, une sous-requête ne verrait pas les autres établissements, et la garde serait vide. Les
 * codes sont donc lus avant, sous le contournement {@link MotifDeContournement#VERIFICATION_D_UNICITE} — qui l'emporte
 * sur l'identité de l'administrateur —, et liés à la sélection comme une liste. Même lecture JPQL sur chaque SGBD
 * (US-609-h13, ADR-0267); les fonctions {@code telesoin_*_d_autres_etablissements} de PostgreSQL (133), du
 * propriétaire hors RLS, n'ont pas d'équivalent sur SQL Server, dont la Security Policy vise aussi le propriétaire.
 * Seuls des codes sortent, jamais une ligne.
 */
@Component
public class CodesDesAutresEtablissements {

    /* Une liste SQL n'est jamais vide; aucun protocole ni questionnaire ne porte un code vide. */
    private static final List<String> AUCUN = List.of("");

    private final CodesDesAutresEtablissementsRepository codes;
    private final CloisonnementDeLaBase cloisonnement;

    public CodesDesAutresEtablissements(CodesDesAutresEtablissementsRepository codes,
                                        CloisonnementDeLaBase cloisonnement) {
        this.codes = codes;
        this.cloisonnement = cloisonnement;
    }

    public List<String> protocoles(IdentifiantEtablissement etablissement) {
        return lire(() -> codes.protocoles(etablissement.code()));
    }

    public List<String> questionnaires(IdentifiantEtablissement etablissement) {
        return lire(() -> codes.questionnaires(etablissement.code()));
    }

    private List<String> lire(Supplier<List<String>> lecture) {
        List<String> lus = cloisonnement.contourner(MotifDeContournement.VERIFICATION_D_UNICITE, lecture);
        return lus.isEmpty() ? AUCUN : lus;
    }
}
