package ca.vinaitsolution.telesoin.domain.interfacage;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Un message HL7 v2 en codage ER7, analysé sans bibliothèque (critère 19.3, ADR-0063) : des segments séparés par un
 * retour de chariot, des champs par le séparateur que déclare MSH. Ce qui ne s'analyse pas est rejeté (AR) avec le
 * code de la table 0357 et le segment en cause : rien d'illisible n'entre, et l'émetteur sait quoi corriger.
 */
public record MessageHl7(Delimiteurs delimiteurs, List<SegmentHl7> segments) {

    private static final Pattern FIN_DE_SEGMENT = Pattern.compile("\r\n|\r|\n");
    private static final Pattern NOM_DE_SEGMENT = Pattern.compile("[A-Z][A-Z0-9]{2}");

    public MessageHl7 {
        segments = List.copyOf(segments);
    }

    /** Le message, ou un rejet qui dit pourquoi il ne se lit pas. */
    public static MessageHl7 analyser(String brut) {
        List<String> lignes = brut == null ? List.of()
                : Arrays.stream(FIN_DE_SEGMENT.split(brut)).filter(ligne -> !ligne.isBlank()).toList();
        if (lignes.isEmpty() || !lignes.getFirst().startsWith("MSH") || lignes.getFirst().length() < 8) {
            throw RefusHl7.rejet(CodeDErreurHl7.SEQUENCE_DE_SEGMENTS, "MSH",
                    "Le message doit commencer par un segment MSH complet.");
        }
        Delimiteurs delimiteurs = delimiteurs(lignes.getFirst());
        List<SegmentHl7> segments = new ArrayList<>();
        for (String ligne : lignes) {
            segments.add(segment(ligne, delimiteurs, segments.size() + 1));
        }
        return new MessageHl7(delimiteurs, segments);
    }

    private static Delimiteurs delimiteurs(String msh) {
        char champ = msh.charAt(3);
        int fin = msh.indexOf(champ, 4);
        String encodage = fin < 0 ? "" : msh.substring(4, fin);
        if (encodage.length() < 4 || encodage.chars().distinct().count() != encodage.length()) {
            throw RefusHl7.rejet(CodeDErreurHl7.TYPE_DE_DONNEE, "MSH",
                    "MSH-2 doit déclarer quatre caractères d'encodage distincts (par exemple ^~\\&).");
        }
        return new Delimiteurs(champ, encodage.charAt(0), encodage.charAt(1), encodage.charAt(2), encodage.charAt(3));
    }

    private static SegmentHl7 segment(String ligne, Delimiteurs delimiteurs, int rang) {
        String nom = ligne.length() < 3 ? ligne : ligne.substring(0, 3);
        boolean separe = ligne.length() == 3 || ligne.length() > 3 && ligne.charAt(3) == delimiteurs.champ();
        if (!NOM_DE_SEGMENT.matcher(nom).matches() || !separe) {
            throw RefusHl7.rejet(CodeDErreurHl7.SEQUENCE_DE_SEGMENTS, nom,
                    "Le segment " + rang + " n'a pas de nom de trois caractères suivi du séparateur de champ.");
        }
        return new SegmentHl7(nom, Arrays.asList(ligne.split(Pattern.quote(String.valueOf(delimiteurs.champ())), -1)),
                delimiteurs);
    }

    /** Le premier segment de ce nom. */
    public Optional<SegmentHl7> premier(String nom) {
        return segments.stream().filter(segment -> segment.nom().equals(nom)).findFirst();
    }

    /** Tous les segments de ce nom, dans l'ordre du message. */
    public List<SegmentHl7> tous(String nom) {
        return segments.stream().filter(segment -> segment.nom().equals(nom)).toList();
    }

    /** Le premier segment de ce nom, exigé : son absence est une erreur de contenu (AE). */
    public SegmentHl7 exiger(String nom) {
        return premier(nom).orElseThrow(() -> RefusHl7.erreur(CodeDErreurHl7.SEQUENCE_DE_SEGMENTS, nom,
                "Le segment " + nom + " est requis pour ce type de message."));
    }

    /**
     * L'identifiant de contrôle (MSH-10) tel qu'il se lit, sans valider le reste de l'en-tête : un rejet d'en-tête
     * (version, champ requis) le reprend en MSA-2 pour que l'émetteur rattache le rejet à son message (ADR-0152).
     * Vide s'il est absent ou trop long pour être un identifiant.
     */
    public Optional<String> identifiantDeControle() {
        return Optional.of(segments.getFirst().champ(10).strip())
                .filter(identifiant -> !identifiant.isEmpty() && identifiant.length() <= EnTeteHl7.LONGUEUR_MAXIMALE);
    }

    /** L'en-tête, validé : type, identifiant et version d'au moins 2.3. */
    public EnTeteHl7 entete() {
        return EnTeteHl7.de(segments.getFirst());
    }
}
