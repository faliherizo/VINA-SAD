package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Port d'accès aux questionnaires et à leurs réponses. */
public interface DepotQuestionnaires {

    /**
     * Version en vigueur d'un questionnaire à une date donnée — jamais « la plus récente ».
     *
     * <p>Celle que l'établissement a publiée, à défaut celle du catalogue commun semé avec la
     * plateforme : deux établissements qui publient le même code ne voient jamais la version de
     * l'autre.
     */
    Optional<VersionQuestionnaire> versionEnVigueur(IdentifiantEtablissement etablissement,
                                                    String codeQuestionnaire, Instant aLaDate);

    /**
     * Une version précise, telle que publiée : c'est elle qu'une réponse référence, et c'est avec
     * ses libellés qu'elle se relit, même si une version plus récente a été publiée le même jour.
     */
    Optional<VersionQuestionnaire> version(IdentifiantEtablissement etablissement, String codeQuestionnaire,
                                           int numeroVersion);

    /** Questionnaires rattachés à un protocole, dans leur version applicable. */
    List<VersionQuestionnaire> pourProtocole(IdentifiantEtablissement etablissement,
                                             VersionDeProtocole protocole, Instant aLaDate);

    /** Formulaires en vigueur pour une destination — ceux qu'un écran peut proposer. */
    List<VersionQuestionnaire> enVigueurPour(IdentifiantEtablissement etablissement,
                                             Destination destination, Instant aLaDate);

    /** Protocole dont on cherche les questionnaires, regroupé pour garder des signatures courtes. */
    record VersionDeProtocole(String code, int numero) {
    }

    void enregistrerReponse(ReponseQuestionnaire reponse);

    List<ReponseQuestionnaire> reponsesDe(ContexteAutorisation contexte, IdentifiantUsager usager,
                                          int limite);

    /** Une fiche ou une réponse de l'établissement du contexte, celle qu'une correction désigne (Devis 4.6). */
    Optional<ReponseQuestionnaire> reponse(ContexteAutorisation contexte, java.util.UUID identifiant);
}
