package ca.vinaitsolution.telesoin.application.facturationusagers;

/** Un relevé exporté : ses octets, leur type et le nom de fichier proposé (US-630, ADR-0250). */
public record DocumentExporte(byte[] contenu, String typeDeContenu, String nomDeFichier) {
}
