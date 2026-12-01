import { toDataURL } from 'qrcode';

/**
 * L'image d'un code QR pour une adresse {@code otpauth://}, produite localement (aucun service extérieur ne voit
 * la clé). Correction d'erreur « M » : lisible sur un écran terni ou une photo un peu floue, sans grossir le code.
 */
export function codeQrDe(adresse: string): Promise<string> {
  return toDataURL(adresse, { errorCorrectionLevel: 'M', margin: 2, width: 220 });
}
