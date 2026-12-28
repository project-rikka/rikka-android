{
  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

  outputs =
    { nixpkgs, ... }:
    let
      pkgs = nixpkgs.legacyPackages.x86_64-linux;
    in
    {
      devShells.x86_64-linux.default = pkgs.mkShellNoCC {
        packages = [
          pkgs.android-tools
          pkgs.e2fsprogs
          pkgs.erofs-utils
          pkgs.gnutar
          pkgs.python3
          pkgs.zstd
        ];
      };
    };
}
