import { http } from "./client";

export interface FarmerInfo {
  showcase?: boolean;
  farmerId: number;
  farmerName: string;
  phone: string;
  village: string;
}

interface RawFarmer {
  showcase?: boolean;
  farmerId: number;
  farmerName: string;
  phone?: string;
  village?: string;
}

function pick(f: RawFarmer): FarmerInfo {
  return {
    showcase: f.showcase === true,
    farmerId: f.farmerId,
    farmerName: f.farmerName,
    phone: f.phone ?? "",
    village: f.village ?? "",
  };
}

/** 获取当前登录农户 */
export async function me(): Promise<FarmerInfo> {
  return pick(await http.get<RawFarmer>("/wxapi/farmer/me"));
}

/** 农户登录（手机号 + 密码） */
export async function login(
  phone: string,
  password: string,
): Promise<FarmerInfo> {
  return pick(
    await http.postForm<RawFarmer>("/wxapi/farmer/login", { phone, password }),
  );
}
