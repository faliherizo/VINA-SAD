package ca.vinaitsolution.telesoin.domain.journal;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/**
 * Port de lecture de la chaîne d'empreintes du journal (ADR-0013).
 *
 * <p>Séparé de {@link DepotJournal} : la vérification n'a besoin ni d'agrégats ni de périodes, et
 * les lectures d'usage n'ont pas à connaître le scellement.
 */
public interface ChaineDuJournal {

    /** Maillons de rang strictement supérieur à {@code apresLeRang}, par rang croissant. */
    List<MaillonDuJournal> maillons(IdentifiantEtablissement etablissement, long apresLeRang, int limite);

    /** Tête enregistrée; l'origine si l'établissement n'a encore rien scellé. */
    TeteDeChaine tete(IdentifiantEtablissement etablissement);

    /** Entrées consignées avant la mise en place du scellement : présentes, mais non vérifiables. */
    long entreesAnterieuresAuScellement(IdentifiantEtablissement etablissement);
}
