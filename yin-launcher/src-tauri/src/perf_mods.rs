//! Mods de desempenho (Sodium, Lithium, FerriteCore, ImmediatelyFast) para o Yin com Fabric.
//! A tabela é gerada a partir de `performanceMods.ts` (mesmos endereços e somas sha512).
//! Porta de `syncPerformanceMods`.

use crate::downloader::{self, Job, Options};
use crate::yin::file_name_from_url;
use std::path::{Path, PathBuf};

/// Mod fixado em uma versão, conferido pela soma sha512.
pub struct PerfMod {
    pub name: &'static str,
    /// Começo do nome do arquivo, para reconhecer o mod em outra versão.
    pub prefix: &'static str,
    pub url: &'static str,
    pub sha512: &'static str,
}

/// Sufixo dos mods desligados (renomeados, sem apagar).
const OFF: &str = ".yin-desligado";

pub fn mods_for(minecraft_version: &str) -> &'static [PerfMod] {
    match minecraft_version {
        "1.20.1" => &[
            PerfMod { name: "Sodium", prefix: "sodium-fabric", url: "https://cdn.modrinth.com/data/AANobbMI/versions/OihdIimA/sodium-fabric-0.5.13%2Bmc1.20.1.jar", sha512: "81c64f9c2d3402dfa43ee54d8f5a054f5243bfb08984e3addcab9fe885073c79c43c1c8c41e8f30b625d26a656f82a8e5f370bbbbf222ff1c08f4b324edb7ea4" },
            PerfMod { name: "Lithium", prefix: "lithium", url: "https://cdn.modrinth.com/data/gvQqBUqZ/versions/iEcXOkz4/lithium-fabric-mc1.20.1-0.11.4.jar", sha512: "31938b7e849609892ffa1710e41f2e163d11876f824452540658c4b53cd13c666dbdad8d200989461932bd9952814c5943e64252530c72bdd5d8641775151500" },
            PerfMod { name: "FerriteCore", prefix: "ferritecore", url: "https://cdn.modrinth.com/data/uXXizFIs/versions/unerR5MN/ferritecore-6.0.1-fabric.jar", sha512: "9b7dc686bfa7937815d88c7bbc6908857cd6646b05e7a96ddbdcada328a385bd4ba056532cd1d7df9d2d7f4265fd48bd49ff683f217f6d4e817177b87f6bc457" },
            PerfMod { name: "ImmediatelyFast", prefix: "ImmediatelyFast", url: "https://cdn.modrinth.com/data/5ZwdcRci/versions/iwYUrQJO/ImmediatelyFast-Fabric-1.5.5%2B1.20.4.jar", sha512: "8733e4f1fcd64581979f93f2580ae9f530e64ba21e90b2a46d4c1bdcb802e5a53a49a160e4dae06ec9e4d7829ea34715c9c9e1c2bfd7238b4de7fccfbc482ffd" },
        ],
        "1.20.4" => &[
            PerfMod { name: "Sodium", prefix: "sodium-fabric", url: "https://cdn.modrinth.com/data/AANobbMI/versions/4GyXKCLd/sodium-fabric-0.5.8%2Bmc1.20.4.jar", sha512: "bd00b956bde1205171e744a6a3780e835fb6928eb667fb2b56467818c979fb1e8c82561380a71a7dbfa1516cd4b6cf9087ca99f1ae066da6d65af2c828b8d554" },
            PerfMod { name: "Lithium", prefix: "lithium", url: "https://cdn.modrinth.com/data/gvQqBUqZ/versions/nMhjKWVE/lithium-fabric-mc1.20.4-0.12.1.jar", sha512: "70bea154eaafb2e4b5cb755cdb12c55d50f9296ab4c2855399da548f72d6d24c0a9f77e3da2b2ea5f47fa91d1258df4d08c6c6f24a25da887ed71cea93502508" },
            PerfMod { name: "FerriteCore", prefix: "ferritecore", url: "https://cdn.modrinth.com/data/uXXizFIs/versions/pguEMpy9/ferritecore-6.0.3-fabric.jar", sha512: "709ab6362dd1dcc432edd1e6c33aafba6f2d12be701bc14911107340f8ac2466779c4e57d8a303f0350c46478f23008e6eeca78e4eadedd0bdee63d4ae72ed9a" },
            PerfMod { name: "ImmediatelyFast", prefix: "ImmediatelyFast", url: "https://cdn.modrinth.com/data/5ZwdcRci/versions/iwYUrQJO/ImmediatelyFast-Fabric-1.5.5%2B1.20.4.jar", sha512: "8733e4f1fcd64581979f93f2580ae9f530e64ba21e90b2a46d4c1bdcb802e5a53a49a160e4dae06ec9e4d7829ea34715c9c9e1c2bfd7238b4de7fccfbc482ffd" },
        ],
        "1.21" => &[
            PerfMod { name: "Sodium", prefix: "sodium-fabric", url: "https://cdn.modrinth.com/data/AANobbMI/versions/u1OEbNKx/sodium-fabric-0.6.13%2Bmc1.21.1.jar", sha512: "13032e064c554fc8671573dadb07bc70e6ea2f68706c65c086c4feb1d2f664346a3414cbf9d1367b42b8d063a35e40f2f967ef9af31642e1f0093b852161fe91" },
            PerfMod { name: "Lithium", prefix: "lithium", url: "https://cdn.modrinth.com/data/gvQqBUqZ/versions/Yu6L8EnD/lithium-fabric-0.15.2%2Bmc1.21.1.jar", sha512: "0422a6694c997aa91ce01fa038bd5d46d7d8d64f0a5abae7420e5a2a10fdcd1e6cf9033f1d95b402a9ba0f07c8c7cf5cfcd3e50ae7c4fe2ac82f39a58583012e" },
            PerfMod { name: "FerriteCore", prefix: "ferritecore", url: "https://cdn.modrinth.com/data/uXXizFIs/versions/wmIZ4wP4/ferritecore-7.0.0-fabric.jar", sha512: "0f2f9b5aebd71ef3064fc94df964296ac6ee8ea12221098b9df037bdcaaca7bccd473c981795f4d57ff3d49da3ef81f13a42566880b9f11dc64645e9c8ad5d4f" },
            PerfMod { name: "ImmediatelyFast", prefix: "ImmediatelyFast", url: "https://cdn.modrinth.com/data/5ZwdcRci/versions/aLnBqxFW/ImmediatelyFast-Fabric-1.6.15%2B1.21.1.jar", sha512: "d4ac2d574d80000cd59b0b362706a6f86778bfc717748dca854f05ee8d09ce158738488e58c6b8ee05d5e54017f05b6c66c3bcaa3fa357d38cbfd75893dda9f4" },
        ],
        "1.21.1" => &[
            PerfMod { name: "Sodium", prefix: "sodium-fabric", url: "https://cdn.modrinth.com/data/AANobbMI/versions/SMxNOGZ6/sodium-fabric-0.8.13%2Bmc1.21.1.jar", sha512: "8614a374593698069a80ac74de8cd9c28f3928d16819a0e0d6320b538e823f7e54e8be06d5ea5a9c268beb0e02073209d1f831a02dede851588b972367680853" },
            PerfMod { name: "Lithium", prefix: "lithium", url: "https://cdn.modrinth.com/data/gvQqBUqZ/versions/N08Z8wog/lithium-fabric-0.15.4%2Bmc1.21.1.jar", sha512: "182064b00e6315e2255b857eaab8eb759e6b042ebd4cc8b855ff0d93f875a5a7188fac49f878d7b29d4ef7e6b6341190ad7f6f6f39f4a6d2c62003468b08e4c6" },
            PerfMod { name: "FerriteCore", prefix: "ferritecore", url: "https://cdn.modrinth.com/data/uXXizFIs/versions/sOzRw3CG/ferritecore-7.0.3-fabric.jar", sha512: "3ad31620fac4ff44327dc7dedbe162b2d978f3f246dc16255a6e400ce9592a0d326fe36a626f3c1bf30a11f813093cbb4dcc107af039cff724d0cdf648541fdf" },
            PerfMod { name: "ImmediatelyFast", prefix: "ImmediatelyFast", url: "https://cdn.modrinth.com/data/5ZwdcRci/versions/aLnBqxFW/ImmediatelyFast-Fabric-1.6.15%2B1.21.1.jar", sha512: "d4ac2d574d80000cd59b0b362706a6f86778bfc717748dca854f05ee8d09ce158738488e58c6b8ee05d5e54017f05b6c66c3bcaa3fa357d38cbfd75893dda9f4" },
        ],
        "1.21.4" => &[
            PerfMod { name: "Sodium", prefix: "sodium-fabric", url: "https://cdn.modrinth.com/data/AANobbMI/versions/c3YkZvne/sodium-fabric-0.6.13%2Bmc1.21.4.jar", sha512: "2c72ca2ddfd27e29ff6c24fccdf6f3d80857bd1014c707017f96cb4a424f94918e53ba21d85f22e3c9171803f8d2c12c99ae857d38d8e85546cc65960b95a2f1" },
            PerfMod { name: "Lithium", prefix: "lithium", url: "https://cdn.modrinth.com/data/gvQqBUqZ/versions/u8pHPXJl/lithium-fabric-0.15.3%2Bmc1.21.4.jar", sha512: "b8b541c0e968571c8972872b342e34b92573bc9210d455dc1349589f30a67a90d930dbfd99b176ab9b110350ceb53e11118378dc13a35e83a9090826627bdac0" },
            PerfMod { name: "FerriteCore", prefix: "ferritecore", url: "https://cdn.modrinth.com/data/uXXizFIs/versions/7KqeXPRS/ferritecore-7.1.3-fabric.jar", sha512: "74487d6efa6e973914665d0fdf366156c47e26a0e52a492ec5d5b68d7ea331535fa2cb46eb95a8846e3b2f0318bbcfdff3885df0bfce1bc83696b211d95e9863" },
            PerfMod { name: "ImmediatelyFast", prefix: "ImmediatelyFast", url: "https://cdn.modrinth.com/data/5ZwdcRci/versions/gF6yVXr9/ImmediatelyFast-Fabric-1.8.7%2B1.21.4.jar", sha512: "d87936711818545a92b932897a0dd9f3e692470ce9acf3e576b4989bf5c8f8579833b762aa2394f8f05e16b8a613fde666897cd88adccdd29e529d31eb3f8a66" },
        ],
        "1.21.6" => &[
            PerfMod { name: "Sodium", prefix: "sodium-fabric", url: "https://cdn.modrinth.com/data/AANobbMI/versions/7pwil2dy/sodium-fabric-0.7.3%2Bmc1.21.8.jar", sha512: "2c7fe998cd7d20c6decdc944df733db870ab364a64cfdbd4c504c1f4f11d3e41dc1b29555e73fbafc051b4c4fbfbd7b5262d13b9d874f4b1b8860de8aefeac53" },
            PerfMod { name: "Lithium", prefix: "lithium", url: "https://cdn.modrinth.com/data/gvQqBUqZ/versions/XWGBHYcB/lithium-fabric-0.17.0%2Bmc1.21.6.jar", sha512: "a8d6a8b69ae2b10dd0cf8f8149260d5bdbd2583147462bad03380014edd857852972b967d97df69728333d8836b1e9db8997712ea26365ddb8a05b8c845c6534" },
            PerfMod { name: "FerriteCore", prefix: "ferritecore", url: "https://cdn.modrinth.com/data/uXXizFIs/versions/LdlksamY/ferritecore-8.0.4-fabric.jar", sha512: "8be6c49aa5900f434c082f505a48cf6bafc70bb43e9b9d4e0e42524605d2d22f968bc3a0c0048190a5296fd3cc696d8c3a7329dc8a022792f920e83ece47e5b6" },
            PerfMod { name: "ImmediatelyFast", prefix: "ImmediatelyFast", url: "https://cdn.modrinth.com/data/5ZwdcRci/versions/9JPEk4KN/ImmediatelyFast-Fabric-1.10.3%2B1.21.6.jar", sha512: "5ce151a063a5c95b1192cb98af6e6281b463c64dc3ce0f5eeeced1b7f8cc856b54ec5fba965ba71c54d3e9aca175b77406d101b19ef61ad6373884d0beec0996" },
        ],
        "1.21.7" => &[
            PerfMod { name: "Sodium", prefix: "sodium-fabric", url: "https://cdn.modrinth.com/data/AANobbMI/versions/7pwil2dy/sodium-fabric-0.7.3%2Bmc1.21.8.jar", sha512: "2c7fe998cd7d20c6decdc944df733db870ab364a64cfdbd4c504c1f4f11d3e41dc1b29555e73fbafc051b4c4fbfbd7b5262d13b9d874f4b1b8860de8aefeac53" },
            PerfMod { name: "Lithium", prefix: "lithium", url: "https://cdn.modrinth.com/data/gvQqBUqZ/versions/77EtzYFA/lithium-fabric-0.18.0%2Bmc1.21.7.jar", sha512: "afaf6ddaf0cbae2050d725efd438c4c98141d738a637f0f058dcbaff077ef85af801e2dca138ce9f7f8ba3a169dc6af1c9f56736b255c6ea13363f8a1be8ecdb" },
            PerfMod { name: "FerriteCore", prefix: "ferritecore", url: "https://cdn.modrinth.com/data/uXXizFIs/versions/LdlksamY/ferritecore-8.0.4-fabric.jar", sha512: "8be6c49aa5900f434c082f505a48cf6bafc70bb43e9b9d4e0e42524605d2d22f968bc3a0c0048190a5296fd3cc696d8c3a7329dc8a022792f920e83ece47e5b6" },
            PerfMod { name: "ImmediatelyFast", prefix: "ImmediatelyFast", url: "https://cdn.modrinth.com/data/5ZwdcRci/versions/WbU84LUp/ImmediatelyFast-Fabric-1.11.2%2B1.21.7.jar", sha512: "af54156c14c6b5b6d4b65e2e8b1350c1c4d59a040fc5807d419bc4aaefc9d10aeb77671c6f91aa263325b57c85787021087ceebb8ff6ad95cb71b4f62694f8a6" },
        ],
        "1.21.8" => &[
            PerfMod { name: "Sodium", prefix: "sodium-fabric", url: "https://cdn.modrinth.com/data/AANobbMI/versions/7pwil2dy/sodium-fabric-0.7.3%2Bmc1.21.8.jar", sha512: "2c7fe998cd7d20c6decdc944df733db870ab364a64cfdbd4c504c1f4f11d3e41dc1b29555e73fbafc051b4c4fbfbd7b5262d13b9d874f4b1b8860de8aefeac53" },
            PerfMod { name: "Lithium", prefix: "lithium", url: "https://cdn.modrinth.com/data/gvQqBUqZ/versions/qxIL7Kb8/lithium-fabric-0.18.1%2Bmc1.21.8.jar", sha512: "ef3e0820c7c831c352cbd5afa4a1f4ff73db0fa3c4e4428ba35ad2faeb8e7bce8ae4805a04934be82099012444a70c0a2cf2049f2af95fe688ca84d94d1c4672" },
            PerfMod { name: "FerriteCore", prefix: "ferritecore", url: "https://cdn.modrinth.com/data/uXXizFIs/versions/LdlksamY/ferritecore-8.0.4-fabric.jar", sha512: "8be6c49aa5900f434c082f505a48cf6bafc70bb43e9b9d4e0e42524605d2d22f968bc3a0c0048190a5296fd3cc696d8c3a7329dc8a022792f920e83ece47e5b6" },
            PerfMod { name: "ImmediatelyFast", prefix: "ImmediatelyFast", url: "https://cdn.modrinth.com/data/5ZwdcRci/versions/zihthChu/ImmediatelyFast-Fabric-1.12.6%2B1.21.8.jar", sha512: "ad7c0190b952d4714a77437d91fc58eb7f25955f1c442873b29db060791210c80d0abc6d5de0313cced4d5274bebf72b9460af9f17037488362adb17baf151f1" },
        ],
        "1.21.9" => &[
            PerfMod { name: "Sodium", prefix: "sodium-fabric", url: "https://cdn.modrinth.com/data/AANobbMI/versions/sFfidWgd/sodium-fabric-0.7.3%2Bmc1.21.10.jar", sha512: "1cccdc75d972f5c176a488dcc84cce7320b608a2d105412f2847245affbf5aa22b1995eda392132453fa6e1a9154ac99a87acaf8d7989b9f1a23ac1059a93daf" },
            PerfMod { name: "Lithium", prefix: "lithium", url: "https://cdn.modrinth.com/data/gvQqBUqZ/versions/L1sSIxFm/lithium-fabric-0.19.2%2Bmc1.21.9.jar", sha512: "ecbebb18f82e589c1d24056b6cfe6a923acb8fea5dd038ed931568db7dc8dad1cfe4b42f9c0f7752ba45f39d4f0cab219deb61fcb54bcc7252c9fe34afc2549a" },
            PerfMod { name: "FerriteCore", prefix: "ferritecore", url: "https://cdn.modrinth.com/data/uXXizFIs/versions/bPLllEgi/ferritecore-8.1.0-fabric.jar", sha512: "0596c83d69867380260e20500e5ab184415a1178317464c2b7c8c68a87db435fbe7a80b22b4f50b56558d6506f7dbb35ad7bda16f46eab5b79d38f0d726f08f5" },
            PerfMod { name: "ImmediatelyFast", prefix: "ImmediatelyFast", url: "https://cdn.modrinth.com/data/5ZwdcRci/versions/3y7bkspf/ImmediatelyFast-Fabric-1.13.7%2B1.21.10.jar", sha512: "077c3c604b19a2a4c296a3b5363ff9ad87ba9db084b31b90b4fc5764e8ad2b288a0d2c5b90673c426f6e45f53228f4a34b3401acfbc667f4b02d1f673585fccf" },
        ],
        "1.21.10" => &[
            PerfMod { name: "Sodium", prefix: "sodium-fabric", url: "https://cdn.modrinth.com/data/AANobbMI/versions/sFfidWgd/sodium-fabric-0.7.3%2Bmc1.21.10.jar", sha512: "1cccdc75d972f5c176a488dcc84cce7320b608a2d105412f2847245affbf5aa22b1995eda392132453fa6e1a9154ac99a87acaf8d7989b9f1a23ac1059a93daf" },
            PerfMod { name: "Lithium", prefix: "lithium", url: "https://cdn.modrinth.com/data/gvQqBUqZ/versions/NsswKiwi/lithium-fabric-0.20.1%2Bmc1.21.10.jar", sha512: "79b2892d123f3bb12649927dd8fccc25c955ff38a19f3aba7cd0180c4cf5506c2a76d49418b13050f90bba7bb59f3623af06e8a275e2ae8c63808084043902bb" },
            PerfMod { name: "FerriteCore", prefix: "ferritecore", url: "https://cdn.modrinth.com/data/uXXizFIs/versions/bPLllEgi/ferritecore-8.1.0-fabric.jar", sha512: "0596c83d69867380260e20500e5ab184415a1178317464c2b7c8c68a87db435fbe7a80b22b4f50b56558d6506f7dbb35ad7bda16f46eab5b79d38f0d726f08f5" },
            PerfMod { name: "ImmediatelyFast", prefix: "ImmediatelyFast", url: "https://cdn.modrinth.com/data/5ZwdcRci/versions/9hztj0xA/ImmediatelyFast-Fabric-1.13.6%2B1.21.10.jar", sha512: "8a27787f33b524c53d30d95b2fb2eb074d8041d88aebcc7969f25c588a87008c4cd3e09048932a1ff628eb5abc20529173ebbe0ccee92a77bc9ffa5313244db8" },
        ],
        "1.21.11" => &[
            PerfMod { name: "Sodium", prefix: "sodium-fabric", url: "https://cdn.modrinth.com/data/AANobbMI/versions/rkdTcxoT/sodium-fabric-0.8.14%2Bmc1.21.11.jar", sha512: "04c43f9e8534b87a52c42ffd51b0e344d4ef92dc9cc52da33d13af6a18bf74b05380d2027f1e0db982698d0aff274c42741c1e21b313b0cd75ed3af005fc98d9" },
            PerfMod { name: "Lithium", prefix: "lithium", url: "https://cdn.modrinth.com/data/gvQqBUqZ/versions/Ow7wA0kG/lithium-fabric-0.21.4%2Bmc1.21.11.jar", sha512: "f14a5c3d2fad786347ca25083f902139694f618b7c103947f2fd067a7c5ee88a63e1ef8926f7d693ea79ed7d00f57317bae77ef9c2d630bf5ed01ac97a752b94" },
            PerfMod { name: "FerriteCore", prefix: "ferritecore", url: "https://cdn.modrinth.com/data/uXXizFIs/versions/Ii0gP3D8/ferritecore-8.2.0-fabric.jar", sha512: "3210926a82eb32efd9bcebabe2f6c053daf5c4337eebc6d5bacba96d283510afbde646e7e195751de795ec70a2ea44fef77cb54bf22c8e57bb832d6217418869" },
            PerfMod { name: "ImmediatelyFast", prefix: "ImmediatelyFast", url: "https://cdn.modrinth.com/data/5ZwdcRci/versions/4EwhsTu7/ImmediatelyFast-Fabric-1.14.3%2B1.21.11.jar", sha512: "2564cb28259352c3aa5759aceca62667de08a7860a40910dad40a043af851a074b2d75cef50b9fa6f1971febb3a5ecebe4067cbd4b60e63ef711b85f4bc21407" },
        ],
        "26.4" => &[
            PerfMod { name: "Sodium", prefix: "sodium-fabric", url: "https://cdn.modrinth.com/data/AANobbMI/versions/Q5eO2uNw/sodium-fabric-0.9.4%2Bmc26.4.jar", sha512: "e4dea8840af5397584f0b665b6acc551ce0170e41f47428b11f18755269203c7ab3133d89e171ea28af14dfdad279e328252246e7d1d137315e258df6cb3f391" },
            PerfMod { name: "Lithium", prefix: "lithium", url: "https://cdn.modrinth.com/data/gvQqBUqZ/versions/TeGISspc/lithium-fabric-0.27.0%2Bmc26.4.jar", sha512: "1d0913abd81d71841010208f813e9c641a3072ee85a28f2fedc10138ac83d4a395270b624f7157431d31f73bfe2207c367ac82aa436963a62c0e69ed40ede0d6" },
            PerfMod { name: "FerriteCore", prefix: "ferritecore", url: "https://cdn.modrinth.com/data/uXXizFIs/versions/d5ddUdiB/ferritecore-9.0.0-fabric.jar", sha512: "d81fa97e11784c19d42f89c2f433831d007603dd7193cee45fa177e4a6a9c52b384b198586e04a0f7f63cd996fed713322578bde9a8db57e1188854ae5cbe584" },
            PerfMod { name: "ImmediatelyFast", prefix: "ImmediatelyFast", url: "https://cdn.modrinth.com/data/5ZwdcRci/versions/VMPIPJjH/ImmediatelyFast-Fabric-1.18.0%2B26.4.jar", sha512: "b17df2327e6053c9568cbee7bcd0f283b93f9520ebc70b5cfcd1499261ef8253d6216d932b1a288b561b2809c35804688df7f6948dae16f55a733d0b8be9895f" },
        ],
        "26.1" => &[
            PerfMod { name: "Sodium", prefix: "sodium-fabric", url: "https://cdn.modrinth.com/data/AANobbMI/versions/uGvVQBnw/sodium-fabric-0.8.9%2Bmc26.1.1.jar", sha512: "74f9dc8963b5258226837cc361ba6b525da734ab4fa5f05d1862bc6e9175f4fa81ca3d49443e2fb85be144d06042f0d65cbcceefc391043af857b38aa2614ae8" },
            PerfMod { name: "Lithium", prefix: "lithium", url: "https://cdn.modrinth.com/data/gvQqBUqZ/versions/Oqq8TOAV/lithium-fabric-0.24.7%2Bmc26.1.2.jar", sha512: "37240bdbf93c19fdc6aa632d89223639f0ef9d923ee1793b33d624946b0482cc972834049ed07d71db3494e16c9de68e755937aac7c4ac5d7291bd38c1425899" },
            PerfMod { name: "FerriteCore", prefix: "ferritecore", url: "https://cdn.modrinth.com/data/uXXizFIs/versions/d5ddUdiB/ferritecore-9.0.0-fabric.jar", sha512: "d81fa97e11784c19d42f89c2f433831d007603dd7193cee45fa177e4a6a9c52b384b198586e04a0f7f63cd996fed713322578bde9a8db57e1188854ae5cbe584" },
            PerfMod { name: "ImmediatelyFast", prefix: "ImmediatelyFast", url: "https://cdn.modrinth.com/data/5ZwdcRci/versions/xOA9hbpf/ImmediatelyFast-Fabric-1.15.3%2B26.1.jar", sha512: "b665037aee8e76e330f068f640b340b97ce8c0c0e940dfccda8a5b00f772dfa9b2d20594bb950e4f2595b359ad3c27190a4d998da28d4507a9747ab507980d11" },
        ],
        _ => &[],
    }
}

pub fn mod_file(m: &PerfMod) -> String {
    file_name_from_url(m.url)
}

/// Liga ou desliga os mods de desempenho na mods/. Ligando, baixa os que faltam; um mod que já está lá,
/// em qualquer versão, ligado ou desligado pela pessoa, fica como está. Desligando, nada é apagado.
/// Devolve os nomes dos que foram baixados agora.
pub async fn sync(game_dir: &Path, minecraft_version: &str, enabled: bool, opts: Options) -> Result<Vec<String>, String> {
    let mods = mods_for(minecraft_version);
    if mods.is_empty() {
        return Ok(Vec::new());
    }
    let mods_dir = game_dir.join("mods");
    std::fs::create_dir_all(&mods_dir).map_err(|e| e.to_string())?;
    for m in mods {
        let active = mods_dir.join(mod_file(m));
        let off = PathBuf::from(format!("{}{OFF}", active.display()));
        let (from, to) = if enabled { (off, active) } else { (active, off) };
        if from.exists() && !to.exists() {
            std::fs::rename(&from, &to).map_err(|e| e.to_string())?;
        }
    }
    if !enabled {
        return Ok(Vec::new());
    }
    let present: Vec<String> = std::fs::read_dir(&mods_dir)
        .map(|rd| {
            rd.flatten()
                .map(|e| e.file_name().to_string_lossy().to_lowercase())
                .filter(|f| f.ends_with(".jar") || f.ends_with(".disabled"))
                .collect()
        })
        .unwrap_or_default();
    let missing: Vec<&PerfMod> = mods
        .iter()
        .filter(|m| {
            let prefix = m.prefix.to_lowercase();
            !present.iter().any(|f| f.starts_with(&prefix))
        })
        .collect();
    if missing.is_empty() {
        return Ok(Vec::new());
    }
    let jobs: Vec<Job> = missing
        .iter()
        .map(|m| Job {
            url: m.url.to_string(),
            dest: mods_dir.join(mod_file(m)),
            sha1: None,
            sha256: None,
            sha512: Some(m.sha512.to_string()),
            size: None,
        })
        .collect();
    downloader::run("Mods de desempenho", jobs, opts, |_| {}).await?;
    Ok(missing.iter().map(|m| m.name.to_string()).collect())
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::time::Duration;

    fn opts() -> Options {
        Options { concurrency: 2, retries: 0, timeout: Duration::from_secs(5) }
    }

    #[test]
    fn tabela_tem_quatro_mods_por_versao() {
        for v in ["1.20.1", "1.21.4", "26.1"] {
            assert_eq!(mods_for(v).len(), 4, "{v}");
        }
        assert!(mods_for("1.19.4").is_empty());
        assert!(mods_for("1.21.4").iter().all(|m| m.sha512.len() == 128));
    }

    #[test]
    fn com_os_quatro_presentes_nao_baixa_e_religa_os_desligados() {
        let dir = std::env::temp_dir().join(format!("yin-perf-{}", rand::random::<u64>()));
        let mods = dir.join("mods");
        std::fs::create_dir_all(&mods).unwrap();
        for m in mods_for("1.21.4") {
            std::fs::write(mods.join(format!("{}{OFF}", mod_file(m))), b"x").unwrap();
        }
        let rt = tokio::runtime::Builder::new_current_thread().enable_all().build().unwrap();
        // Os quatro prefixos já existem (desligados): ligar só renomeia, sem rede.
        let added = rt.block_on(sync(&dir, "1.21.4", true, opts())).unwrap();
        assert!(added.is_empty());
        for m in mods_for("1.21.4") {
            assert!(mods.join(mod_file(m)).exists(), "{}", m.name);
        }
        // Desligar renomeia de volta, sem apagar nada.
        rt.block_on(sync(&dir, "1.21.4", false, opts())).unwrap();
        assert!(mods.join(format!("{}{OFF}", mod_file(&mods_for("1.21.4")[0]))).exists());
        std::fs::remove_dir_all(&dir).ok();
    }
}

