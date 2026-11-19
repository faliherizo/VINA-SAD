package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Famille de sources du dossier qui préremplissent un formulaire (critère 4.4 du Devis, ADR-0032).
 *
 * <p>Chaque famille lit <strong>par les ports de son contexte</strong> — la fiche par
 * {@code DepotUsagers}, le dossier de santé par sa seule porte {@code LectureDuDossierDeSante}
 * (AD-36), les mesures par {@code DepotMesures} — et ne rend que des valeurs textuelles datées.
 * Ajouter une source, c'est ajouter une famille ou une déclaration : le catalogue et les écrans la
 * découvrent sans modification (OCP).
 */
public interface SourcesDuDossier {

    /** Une source telle que le concepteur la choisit : son code, son libellé, le type de champ qui lui va. */
    record SourceDeclaree(String code, String libelle, TypeQuestion typeConseille) {
    }

    List<SourceDeclaree> declarees();

    /**
     * Lit les sources demandées parmi celles que la famille déclare; une source sans donnée au
     * dossier est simplement absente du résultat.
     */
    Map<String, OrigineDuPreremplissage> lire(ContexteAutorisation contexte, IdentifiantUsager usager,
                                              Set<String> codes, Instant maintenant);
}
