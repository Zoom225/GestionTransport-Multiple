function Read-DemoPasswordLine {
    param([string]$Prompt)
    $secret = Read-Host -Prompt $Prompt -AsSecureString
    if (!$secret) { throw 'Saisie annulee.' }
    $pointer = [IntPtr]::Zero
    $bytes = $null
    try {
        $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret)
        $bytes = [Text.Encoding]::UTF8.GetBytes([Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer))
        [Convert]::ToBase64String($bytes)
    } finally {
        if ($bytes) { [Array]::Clear($bytes, 0, $bytes.Length) }
        if ($pointer -ne [IntPtr]::Zero) { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer) }
        $secret.Dispose()
    }
}
