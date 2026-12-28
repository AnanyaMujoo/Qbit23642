package robotparts.electronics;

import com.qualcomm.robotcore.hardware.DcMotorEx;

import java.lang.reflect.Proxy;

/** Stands in for a motor that isn't in the configuration. It accepts every call and does nothing. */
public class MissingMotor {

    private MissingMotor(){}

    public static DcMotorEx create(){
        return (DcMotorEx) Proxy.newProxyInstance(DcMotorEx.class.getClassLoader(), new Class<?>[]{DcMotorEx.class},
                (proxy, method, args) -> {
                    Class<?> type = method.getReturnType();
                    if(type == boolean.class) return false;
                    if(type == int.class) return 0;
                    if(type == double.class) return 0.0;
                    if(type == String.class) return "missing motor";
                    if(type.isEnum()) return type.getEnumConstants()[0];
                    return null;
                });
    }
}
